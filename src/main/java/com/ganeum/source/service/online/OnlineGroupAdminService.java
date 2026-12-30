package com.ganeum.source.service.online;

import com.ganeum.catalog.AmountUnit;
import com.ganeum.catalog.ProductDetails;
import com.ganeum.catalog.ProductEditor;
import com.ganeum.catalog.ProductRegistry;
import com.ganeum.catalog.ProductSource;
import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import com.ganeum.global.pagination.IdCursor;
import com.ganeum.source.dto.LinkedOnlineGroupListResponse;
import com.ganeum.source.dto.LinkedOnlineGroupResponse;
import com.ganeum.source.dto.OnlineGroupApproveRequest;
import com.ganeum.source.dto.OnlineGroupLinkRequest;
import com.ganeum.source.dto.OnlineGroupLinkRequest.LinkedListing;
import com.ganeum.source.dto.OnlineGroupListResponse;
import com.ganeum.source.dto.OnlineGroupListResponse.Group;
import com.ganeum.source.dto.OnlineGroupResponse;
import com.ganeum.source.dto.OnlineGroupResponse.Product;
import com.ganeum.source.online.WaitingReason;
import com.ganeum.source.repository.bulk.OnlineGroupBulkRepository;
import com.ganeum.source.repository.bulk.OnlineGroupBulkRepository.ListingChoice;
import com.ganeum.source.repository.query.LinkedOnlineGroupQueryRepository;
import com.ganeum.source.repository.query.LinkedOnlineGroupQueryRepository.LinkedGroup;
import com.ganeum.source.repository.query.OnlineGroupQueryRepository;
import com.ganeum.source.repository.query.OnlineGroupQueryRepository.ListingCountCursor;
import com.ganeum.source.repository.query.OnlineGroupQueryRepository.WaitingGroup;
import com.ganeum.source.service.reference.ReferenceService;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class OnlineGroupAdminService {

    private static final String WAITING = "WAITING";
    private static final String LINKED = "LINKED";
    private static final String SKIPPED = "SKIPPED";
    private static final String NO_GRADE = "";
    private static final String SOURCE_KEY_PREFIX = "온라인:";

    // 묶음은 한 개 용량이 같은 판매글을 모은 것이라 늘 한 개짜리다.
    private static final int SINGLE_PACK = 1;

    private final OnlineGroupQueryRepository onlineGroupQueryRepository;
    private final LinkedOnlineGroupQueryRepository linkedOnlineGroupQueryRepository;
    private final OnlineGroupBulkRepository onlineGroupBulkRepository;
    private final ProductRegistry productRegistry;
    private final ReferenceService referenceService;

    // 한 개 더 읽어서 다음 페이지가 있는지 안다.
    public OnlineGroupListResponse getGroups(Boolean approvable, String cursor, int limit) {
        List<WaitingGroup> fetchedGroups = onlineGroupQueryRepository.findWaitingPage(
                approvable, ListingCountCursorCodec.decode(cursor), limit + 1);
        int totalCount = onlineGroupQueryRepository.countWaiting(approvable);
        if (fetchedGroups.size() <= limit) {
            return new OnlineGroupListResponse(toItems(fetchedGroups), null, totalCount);
        }
        List<WaitingGroup> pageGroups = fetchedGroups.subList(0, limit);
        WaitingGroup lastGroup = pageGroups.getLast();
        String nextCursor =
                ListingCountCursorCodec.encode(new ListingCountCursor(lastGroup.listingCount(), lastGroup.id()));
        return new OnlineGroupListResponse(toItems(pageGroups), nextCursor, totalCount);
    }

    public OnlineGroupResponse getGroup(long groupId) {
        WaitingGroup group = onlineGroupQueryRepository
                .findWaiting(groupId)
                .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        return new OnlineGroupResponse(
                String.valueOf(group.id()),
                group.name(),
                group.size(),
                group.itemId(),
                group.listingCount(),
                null,
                SINGLE_PACK,
                describe(group.waitingReason()),
                onlineGroupQueryRepository.findListingsWithPrice(groupId),
                onlineGroupQueryRepository.findActiveProducts(group.itemId()));
    }

    public LinkedOnlineGroupListResponse getLinkedGroups(String query, String cursor, int limit) {
        List<LinkedGroup> fetchedGroups =
                linkedOnlineGroupQueryRepository.findPage(query, IdCursor.decode(cursor), limit + 1);
        int totalCount = linkedOnlineGroupQueryRepository.count(query);
        if (fetchedGroups.size() <= limit) {
            return new LinkedOnlineGroupListResponse(toLinkedItems(fetchedGroups), null, totalCount);
        }
        List<LinkedGroup> pageGroups = fetchedGroups.subList(0, limit);
        return new LinkedOnlineGroupListResponse(
                toLinkedItems(pageGroups), IdCursor.encode(pageGroups.getLast().linkId()), totalCount);
    }

    public LinkedOnlineGroupResponse getLinkedGroup(long groupId) {
        LinkedGroup group =
                linkedOnlineGroupQueryRepository.find(groupId).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
        return new LinkedOnlineGroupResponse(
                String.valueOf(group.id()),
                group.name(),
                group.size(),
                group.itemId(),
                group.listingCount(),
                new Product(group.productId(), group.productName()),
                onlineGroupQueryRepository.findListingsWithPrice(groupId));
    }

    public void approve(OnlineGroupApproveRequest request) {
        Set<Long> itemIds = new HashSet<>();
        productRegistry.change(editor -> {
            List<WaitingGroup> groups = onlineGroupQueryRepository.findApprovableForUpdate(request.groupIds());
            if (groups.size() != request.groupIds().size()) {
                throw new ApiException(ErrorCode.CONFLICT, "목록을 연 뒤에 바뀐 상품이 있어요. 다시 확인해 주세요.");
            }
            for (WaitingGroup group : groups) {
                linkTo(register(editor, group), group.id(), editor);
                itemIds.add(group.itemId());
            }
            onlineGroupBulkRepository.markLinked(
                    groups.stream().map(WaitingGroup::id).toList());
        });
        referenceService.recalculateChangedItems(ProductSource.ONLINE, itemIds);
    }

    public void link(long groupId, OnlineGroupLinkRequest request) {
        productRegistry.change(editor -> {
            WaitingGroup group = lockWaiting(groupId);
            checkListings(groupId, request.listings());
            onlineGroupBulkRepository.saveListingChoices(
                    groupId,
                    request.listings().stream()
                            .map(listing -> new ListingChoice(listing.id(), listing.packCount(), listing.included()))
                            .toList());
            linkTo(chooseProduct(editor, group, request.productId()), groupId, editor);
            onlineGroupBulkRepository.changeStatus(groupId, LINKED, null);
        });
        recalculateReferences(groupId);
    }

    public void skip(long groupId) {
        productRegistry.change(editor -> {
            lockWaiting(groupId);
            onlineGroupBulkRepository.changeStatus(groupId, SKIPPED, null);
        });
    }

    public void reopen(long groupId) {
        productRegistry.change(editor -> {
            String status = onlineGroupQueryRepository
                    .findStatus(groupId)
                    .orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
            if (status.equals(WAITING)) {
                return;
            }
            editor.unlink(ProductSource.ONLINE, String.valueOf(groupId));
            editor.retireUnlinkedOnlineProduct(SOURCE_KEY_PREFIX + groupId);
            onlineGroupBulkRepository.changeStatus(groupId, WAITING, WaitingReason.REOPENED);
        });
        recalculateReferences(groupId);
    }

    private void recalculateReferences(long groupId) {
        onlineGroupQueryRepository
                .findItemId(groupId)
                .ifPresent(itemId -> referenceService.recalculateChangedItems(ProductSource.ONLINE, Set.of(itemId)));
    }

    private WaitingGroup lockWaiting(long groupId) {
        onlineGroupBulkRepository.lock(groupId);
        return onlineGroupQueryRepository
                .findWaiting(groupId)
                .orElseThrow(() -> new ApiException(ErrorCode.CONFLICT, "이미 확인한 상품이에요."));
    }

    private void checkListings(long groupId, List<LinkedListing> listings) {
        Set<Long> reviewedIds = listings.stream().map(LinkedListing::id).collect(Collectors.toSet());
        if (reviewedIds.size() != listings.size()) {
            throw new ApiException(ErrorCode.VALIDATION, "같은 판매글이 두 번 들어 있어요.");
        }
        if (!reviewedIds.equals(onlineGroupQueryRepository.findListingIds(groupId))) {
            throw new ApiException(ErrorCode.CONFLICT, "확인하는 동안 판매글이 바뀌었어요. 다시 확인해 주세요.");
        }
    }

    private long chooseProduct(ProductEditor editor, WaitingGroup group, Long productId) {
        if (productId == null) {
            return register(editor, group);
        }
        boolean isProductOfItem = onlineGroupQueryRepository.findActiveProducts(group.itemId()).stream()
                .map(Product::id)
                .anyMatch(productId::equals);
        if (!isProductOfItem) {
            throw new ApiException(ErrorCode.VALIDATION, "이 품목에서 쓰는 상품을 골라 주세요.");
        }
        return productId;
    }

    private static long register(ProductEditor editor, WaitingGroup group) {
        return editor.saveOnlineProduct(
                SOURCE_KEY_PREFIX + group.id(),
                new ProductDetails(
                        group.itemId(),
                        group.name(),
                        group.size(),
                        group.amount(),
                        AmountUnit.valueOf(group.unit()),
                        SINGLE_PACK));
    }

    private static void linkTo(long productId, long groupId, ProductEditor editor) {
        editor.link(productId, ProductSource.ONLINE, String.valueOf(groupId), NO_GRADE);
    }

    private static List<Group> toItems(List<WaitingGroup> groups) {
        return groups.stream()
                .map(group -> new Group(
                        String.valueOf(group.id()),
                        group.name(),
                        group.size(),
                        group.itemId(),
                        group.listingCount(),
                        null))
                .toList();
    }

    private static List<LinkedOnlineGroupListResponse.Group> toLinkedItems(List<LinkedGroup> groups) {
        return groups.stream()
                .map(group -> new LinkedOnlineGroupListResponse.Group(
                        String.valueOf(group.id()),
                        group.name(),
                        group.size(),
                        group.itemId(),
                        group.listingCount(),
                        new Product(group.productId(), group.productName())))
                .toList();
    }

    private static String describe(String waitingReason) {
        if (waitingReason == null) {
            return "";
        }
        return WaitingReason.valueOf(waitingReason).getDescription();
    }
}
