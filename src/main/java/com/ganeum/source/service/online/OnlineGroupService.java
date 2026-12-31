package com.ganeum.source.service.online;

import com.ganeum.catalog.ProductEditor;
import com.ganeum.catalog.ProductRegistry;
import com.ganeum.catalog.ProductSource;
import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.online.ExcludedReason;
import com.ganeum.source.online.GroupedListing;
import com.ganeum.source.online.ItemCandidate;
import com.ganeum.source.online.ListingName;
import com.ganeum.source.online.ListingNameReader;
import com.ganeum.source.online.SizedProduct;
import com.ganeum.source.online.WaitingReason;
import com.ganeum.source.repository.bulk.OnlineGroupBulkRepository;
import com.ganeum.source.repository.bulk.OnlineGroupBulkRepository.ListingReading;
import com.ganeum.source.repository.query.OnlineGroupQueryRepository;
import com.ganeum.source.repository.query.OnlineGroupQueryRepository.UncheckedGroup;
import com.ganeum.source.repository.query.OnlineGroupQueryRepository.UnreadListing;
import com.ganeum.source.service.SourceCollected;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class OnlineGroupService {

    private static final int BATCH_SIZE = 2000;
    private static final String NO_GRADE = "";

    private final OnlineGroupQueryRepository onlineGroupQueryRepository;
    private final OnlineGroupBulkRepository onlineGroupBulkRepository;
    private final ProductRegistry productRegistry;

    @EventListener
    void groupAfterCollection(SourceCollected collected) {
        if (collected.source() == FetchSource.ONLINE_PRICE) {
            groupListings();
        }
    }

    public void groupListings() {
        Map<String, List<ItemCandidate>> candidatesByCode = onlineGroupQueryRepository.findCandidatesByOnlineCode();
        readNewListings(candidatesByCode);
        checkGroups(candidatesByCode);
    }

    public void checkGroups() {
        checkGroups(onlineGroupQueryRepository.findCandidatesByOnlineCode());
    }

    private void readNewListings(Map<String, List<ItemCandidate>> candidatesByCode) {
        List<Long> listingIds = onlineGroupQueryRepository.findUnreadListingIds(candidatesByCode.keySet());
        Map<Long, List<SizedProduct>> productsByItem = findProductsByItem();
        for (int start = 0; start < listingIds.size(); start += BATCH_SIZE) {
            List<Long> batchIds = listingIds.subList(start, Math.min(start + BATCH_SIZE, listingIds.size()));
            onlineGroupBulkRepository.saveReadings(onlineGroupQueryRepository.findListings(batchIds).stream()
                    .map(listing -> read(listing, candidatesByCode, productsByItem))
                    .toList());
        }
    }

    private Map<Long, List<SizedProduct>> findProductsByItem() {
        return onlineGroupQueryRepository.findSizedProducts().stream()
                .collect(Collectors.groupingBy(SizedProduct::itemId));
    }

    private static ListingReading read(
            UnreadListing listing,
            Map<String, List<ItemCandidate>> candidatesByCode,
            Map<Long, List<SizedProduct>> productsByItem) {
        ListingNameReader.Reading reading = ListingNameReader.read(listing.name());
        if (reading.name() == null) {
            return ListingReading.excluded(listing.id(), reading.excludedReason());
        }
        List<ItemCandidate> candidates = listing.itemCodes().stream()
                .flatMap(code -> candidatesByCode.getOrDefault(code, List.of()).stream())
                .distinct()
                .toList();
        return ItemCandidate.choose(
                        candidates, reading.name().cleanName(), reading.name().unit())
                .map(item -> ListingReading.of(
                        listing.id(),
                        item.id(),
                        nameAfterProducts(
                                listing.name(), reading.name(), productsByItem.getOrDefault(item.id(), List.of()))))
                .orElseGet(() -> ListingReading.excluded(listing.id(), ExcludedReason.UNCLEAR_ITEM));
    }

    private static ListingName nameAfterProducts(String listingName, ListingName name, List<SizedProduct> products) {
        return SizedProduct.splitWholePack(SizedProduct.addMarkedBrand(name, listingName, products), products);
    }

    private void checkGroups(Map<String, List<ItemCandidate>> candidatesByCode) {
        if (!onlineGroupQueryRepository.hasUncheckedGroups()) {
            return;
        }
        Map<Long, ItemCandidate> items = candidatesByCode.values().stream()
                .flatMap(Collection::stream)
                .collect(Collectors.toMap(ItemCandidate::id, Function.identity(), (first, second) -> first));
        productRegistry.change(editor -> new GroupChecker(editor, items).check());
    }

    /** 잠그기 전에 읽은 상품 목록으로는 방금 생긴 상품을 놓친다. */
    private class GroupChecker {

        private final ProductEditor editor;
        private final Map<Long, ItemCandidate> items;
        private final List<UncheckedGroup> groups;
        private final Map<Long, List<SizedProduct>> productsByItem;
        private final Map<Long, List<GroupedListing>> listings;
        private final List<Long> linkedGroupIds = new ArrayList<>();
        private final Map<WaitingReason, List<Long>> waitingGroupIds = new EnumMap<>(WaitingReason.class);

        GroupChecker(ProductEditor editor, Map<Long, ItemCandidate> items) {
            this.editor = editor;
            this.items = items;
            // 그사이 품목의 온라인 연결이 끊긴 묶음은 판단할 근거가 없다.
            this.groups = onlineGroupQueryRepository.findUncheckedGroupsForUpdate().stream()
                    .filter(group -> items.containsKey(group.itemId()))
                    .toList();
            this.productsByItem = findProductsByItem();
            this.listings = onlineGroupQueryRepository.findGroupedListings(groups.stream()
                    .filter(group -> group.listingCount() >= WaitingReason.MIN_LISTINGS)
                    .map(UncheckedGroup::id)
                    .toList());
        }

        void check() {
            groups.forEach(this::check);
            onlineGroupBulkRepository.markLinked(linkedGroupIds);
            waitingGroupIds.forEach(onlineGroupBulkRepository::markWaiting);
            log.info(
                    "온라인 묶음 {}개를 확인했다: 상품에 연결 {}개, 승인 대기 {}개",
                    groups.size(),
                    linkedGroupIds.size(),
                    waitingGroupIds
                            .getOrDefault(WaitingReason.NEEDS_APPROVAL, List.of())
                            .size());
        }

        private void check(UncheckedGroup group) {
            List<SizedProduct> namesakes = findNamesakes(group);
            // 온라인 가격은 한 개 값으로 비교하므로 묶음 수만 다른 상품에는 모두 연결한다.
            List<SizedProduct> sameProducts = SizedProduct.findMostSpecific(namesakes.stream()
                    .filter(product -> product.isSameSize(group.name()))
                    .toList());
            if (!sameProducts.isEmpty()) {
                sameProducts.forEach(product -> link(product.id(), group));
                linkedGroupIds.add(group.id());
                return;
            }
            waitingGroupIds
                    .computeIfAbsent(findWaitingReason(group, namesakes), reason -> new ArrayList<>())
                    .add(group.id());
        }

        private List<SizedProduct> findNamesakes(UncheckedGroup group) {
            return productsByItem.getOrDefault(group.itemId(), List.of()).stream()
                    .filter(product -> product.isNamedIn(group.name()))
                    .toList();
        }

        private WaitingReason findWaitingReason(UncheckedGroup group, List<SizedProduct> namesakes) {
            if (namesakes.stream()
                    .anyMatch(product -> product.hasNoPieceSize() || product.isWholePackOf(group.name()))) {
                return WaitingReason.NO_PIECE_SIZE;
            }
            return WaitingReason.of(
                    items.get(group.itemId()), group.name(), listings.getOrDefault(group.id(), List.of()));
        }

        private void link(long productId, UncheckedGroup group) {
            editor.link(productId, ProductSource.ONLINE, String.valueOf(group.id()), NO_GRADE);
        }
    }
}
