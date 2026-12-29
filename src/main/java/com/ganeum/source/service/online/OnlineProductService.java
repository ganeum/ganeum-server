package com.ganeum.source.service.online;

import com.ganeum.catalog.AmountUnit;
import com.ganeum.catalog.ProductDetails;
import com.ganeum.catalog.ProductEditor;
import com.ganeum.catalog.ProductRegistry;
import com.ganeum.catalog.ProductSource;
import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.online.ExcludedReason;
import com.ganeum.source.online.GroupedListing;
import com.ganeum.source.online.ItemCandidate;
import com.ganeum.source.online.ListingName;
import com.ganeum.source.online.ListingNameReader;
import com.ganeum.source.online.WaitingReason;
import com.ganeum.source.repository.bulk.OnlineGroupBulkRepository;
import com.ganeum.source.repository.bulk.OnlineGroupBulkRepository.ListingReading;
import com.ganeum.source.repository.query.OnlineGroupQueryRepository;
import com.ganeum.source.repository.query.OnlineGroupQueryRepository.SizedProduct;
import com.ganeum.source.repository.query.OnlineGroupQueryRepository.UncheckedGroup;
import com.ganeum.source.repository.query.OnlineGroupQueryRepository.UnreadListing;
import com.ganeum.source.service.SourceCollected;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class OnlineProductService {

    private static final int BATCH_SIZE = 2000;
    private static final String NO_GRADE = "";
    private static final String SOURCE_KEY_PREFIX = "온라인:";

    private final OnlineGroupQueryRepository onlineGroupQueryRepository;
    private final OnlineGroupBulkRepository onlineGroupBulkRepository;
    private final ProductRegistry productRegistry;

    @EventListener
    void registerAfterCollection(SourceCollected collected) {
        if (collected.source() == FetchSource.ONLINE_PRICE) {
            registerProducts();
        }
    }

    static String sourceKeyOf(long groupId) {
        return SOURCE_KEY_PREFIX + groupId;
    }

    public void registerProducts() {
        Map<String, List<ItemCandidate>> candidatesByCode = onlineGroupQueryRepository.findCandidatesByOnlineCode();
        readNewListings(candidatesByCode);
        checkGroups(candidatesByCode);
    }

    private void readNewListings(Map<String, List<ItemCandidate>> candidatesByCode) {
        List<Long> listingIds = onlineGroupQueryRepository.findUnreadListingIds(candidatesByCode.keySet());
        for (int start = 0; start < listingIds.size(); start += BATCH_SIZE) {
            List<Long> batchIds = listingIds.subList(start, Math.min(start + BATCH_SIZE, listingIds.size()));
            onlineGroupBulkRepository.saveReadings(onlineGroupQueryRepository.findListings(batchIds).stream()
                    .map(listing -> read(listing, candidatesByCode))
                    .toList());
        }
    }

    private static ListingReading read(UnreadListing listing, Map<String, List<ItemCandidate>> candidatesByCode) {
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
                .map(item -> ListingReading.of(listing.id(), item.id(), reading.name()))
                .orElseGet(() -> ListingReading.excluded(listing.id(), ExcludedReason.UNCLEAR_ITEM));
    }

    private void checkGroups(Map<String, List<ItemCandidate>> candidatesByCode) {
        if (onlineGroupQueryRepository.findUncheckedGroups().isEmpty()) {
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
            this.groups = onlineGroupQueryRepository.findUncheckedGroups().stream()
                    .filter(group -> items.containsKey(group.itemId()))
                    .toList();
            this.productsByItem = onlineGroupQueryRepository.findSizedProducts().stream()
                    .collect(Collectors.groupingBy(SizedProduct::itemId));
            this.listings = onlineGroupQueryRepository.findGroupedListings(groups.stream()
                    .filter(group -> group.listingCount() >= WaitingReason.MIN_LISTINGS)
                    .map(UncheckedGroup::id)
                    .toList());
        }

        void check() {
            groups.forEach(this::check);
            onlineGroupBulkRepository.markLinked(linkedGroupIds);
            waitingGroupIds.forEach(onlineGroupBulkRepository::markWaiting);
            log.info("온라인 묶음 {}개를 확인했다: 상품에 연결 {}개", groups.size(), linkedGroupIds.size());
        }

        private void check(UncheckedGroup group) {
            List<SizedProduct> sameProducts = findSameProducts(group);
            if (!sameProducts.isEmpty()) {
                sameProducts.forEach(product -> link(product.id(), group));
                linkedGroupIds.add(group.id());
                return;
            }
            Optional<WaitingReason> waitingReason = WaitingReason.of(
                    items.get(group.itemId()), group.name(), listings.getOrDefault(group.id(), List.of()));
            if (waitingReason.isPresent()) {
                waitingGroupIds
                        .computeIfAbsent(waitingReason.get(), reason -> new ArrayList<>())
                        .add(group.id());
                return;
            }
            link(editor.saveOnlineProduct(sourceKeyOf(group.id()), toDetails(group)), group);
            linkedGroupIds.add(group.id());
        }

        // 온라인 가격은 한 개 값으로 비교하므로 묶음 수만 다른 상품에는 모두 연결한다.
        private List<SizedProduct> findSameProducts(UncheckedGroup group) {
            return productsByItem.getOrDefault(group.itemId(), List.of()).stream()
                    .filter(product -> ListingNameReader.clean(product.cleanName())
                            .equals(group.name().cleanName()))
                    .filter(product -> isSameSize(product, group.name()))
                    .toList();
        }

        // 참가격에는 「신라면(5개입)」처럼 한 개 용량이 없는 상품이 있어서 이름만 비교한다.
        private static boolean isSameSize(SizedProduct product, ListingName name) {
            if (product.unit() == AmountUnit.EA && product.amount().compareTo(BigDecimal.ONE) == 0) {
                return true;
            }
            return product.unit() == name.unit() && product.amount().compareTo(name.amount()) == 0;
        }

        private void link(long productId, UncheckedGroup group) {
            editor.link(productId, ProductSource.ONLINE, String.valueOf(group.id()), NO_GRADE);
        }

        private static ProductDetails toDetails(UncheckedGroup group) {
            ListingName name = group.name();
            return new ProductDetails(
                    group.itemId(),
                    name.displayName(),
                    name.unit().label(name.amount()),
                    name.amount(),
                    name.unit(),
                    1);
        }
    }
}
