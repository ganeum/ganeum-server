package com.ganeum.source.repository.query;

import static com.ganeum.global.jooq.Tables.ITEM;
import static com.ganeum.global.jooq.Tables.ITEM_ALIAS;
import static com.ganeum.global.jooq.Tables.ITEM_SOURCE_CODE;
import static com.ganeum.global.jooq.Tables.ONLINE_GROUP;
import static com.ganeum.global.jooq.Tables.ONLINE_LISTING;
import static com.ganeum.global.jooq.Tables.ONLINE_LISTING_ITEM;
import static com.ganeum.global.jooq.Tables.ONLINE_PRICE;
import static com.ganeum.global.jooq.Tables.PRODUCT;
import static org.jooq.impl.DSL.coalesce;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.noCondition;
import static org.jooq.impl.DSL.select;

import com.ganeum.catalog.AmountUnit;
import com.ganeum.source.dto.OnlineGroupResponse.Listing;
import com.ganeum.source.dto.OnlineGroupResponse.Product;
import com.ganeum.source.online.GroupedListing;
import com.ganeum.source.online.ItemCandidate;
import com.ganeum.source.online.ListingName;
import com.ganeum.source.online.SizedProduct;
import com.ganeum.source.online.WaitingReason;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record7;
import org.jooq.Records;
import org.jooq.SelectJoinStep;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class OnlineGroupQueryRepository {

    private static final String ONLINE = "ONLINE";
    private static final String KAMIS = "KAMIS";
    private static final String WAITING = "WAITING";

    private final DSLContext dslContext;

    public Map<String, List<ItemCandidate>> findCandidatesByOnlineCode() {
        Map<Long, List<String>> aliases = dslContext
                .select(ITEM_ALIAS.ITEM_ID, ITEM_ALIAS.ALIAS)
                .from(ITEM_ALIAS)
                .fetchGroups(ITEM_ALIAS.ITEM_ID, ITEM_ALIAS.ALIAS);
        Map<String, List<ItemCandidate>> candidates = new HashMap<>();
        dslContext
                .select(
                        ITEM_SOURCE_CODE.CODE,
                        ITEM.ID,
                        ITEM.SOURCE_NAME,
                        ITEM.DISPLAY_NAME,
                        ITEM.COMPARE_UNIT,
                        ITEM.JUDGE_SOURCE)
                .from(ITEM_SOURCE_CODE)
                .join(ITEM)
                .on(ITEM.ID.eq(ITEM_SOURCE_CODE.ITEM_ID))
                .where(ITEM_SOURCE_CODE.SOURCE.eq(ONLINE), ITEM.RETIRED.isFalse())
                .forEach(item -> candidates
                        .computeIfAbsent(item.get(ITEM_SOURCE_CODE.CODE), code -> new ArrayList<>())
                        .add(ItemCandidate.of(
                                item.get(ITEM.ID),
                                item.get(ITEM.SOURCE_NAME),
                                item.get(ITEM.DISPLAY_NAME),
                                aliases.getOrDefault(item.get(ITEM.ID), List.of()),
                                item.get(ITEM.COMPARE_UNIT),
                                KAMIS.equals(item.get(ITEM.JUDGE_SOURCE)))));
        return candidates;
    }

    public List<Long> findUnreadListingIds(Collection<String> onlineCodes) {
        return dslContext
                .selectDistinct(ONLINE_LISTING.ID)
                .from(ONLINE_LISTING_ITEM)
                .join(ONLINE_LISTING)
                .on(ONLINE_LISTING.ID.eq(ONLINE_LISTING_ITEM.LISTING_ID))
                .where(ONLINE_LISTING_ITEM.ITEM_CODE.in(onlineCodes))
                .and(ONLINE_LISTING.GROUP_ID.isNull())
                .and(ONLINE_LISTING.EXCLUDED_REASON.isNull())
                .orderBy(ONLINE_LISTING.ID)
                .fetch(ONLINE_LISTING.ID);
    }

    public List<UnreadListing> findListings(Collection<Long> listingIds) {
        Map<Long, List<String>> itemCodes = dslContext
                .select(ONLINE_LISTING_ITEM.LISTING_ID, ONLINE_LISTING_ITEM.ITEM_CODE)
                .from(ONLINE_LISTING_ITEM)
                .where(ONLINE_LISTING_ITEM.LISTING_ID.in(listingIds))
                .fetchGroups(ONLINE_LISTING_ITEM.LISTING_ID, ONLINE_LISTING_ITEM.ITEM_CODE);
        return dslContext
                .select(ONLINE_LISTING.ID, ONLINE_LISTING.NAME)
                .from(ONLINE_LISTING)
                .where(ONLINE_LISTING.ID.in(listingIds))
                .orderBy(ONLINE_LISTING.ID)
                .fetch(listing ->
                        new UnreadListing(listing.value1(), listing.value2(), itemCodes.get(listing.value1())));
    }

    public boolean hasUncheckedGroups() {
        return dslContext.fetchExists(ONLINE_GROUP, isUnchecked());
    }

    // 판매글을 더하는 중인 묶음을 읽으면 옛 판매글로 판단하므로, 잠긴 묶음은 빼고 다음에 확인한다.
    public List<UncheckedGroup> findUncheckedGroupsForUpdate() {
        return dslContext
                .select(
                        ONLINE_GROUP.ID,
                        ONLINE_GROUP.ITEM_ID,
                        ONLINE_GROUP.CLEAN_NAME,
                        ONLINE_GROUP.NAME,
                        ONLINE_GROUP.AMOUNT,
                        ONLINE_GROUP.UNIT,
                        ONLINE_GROUP.LISTING_COUNT)
                .from(ONLINE_GROUP)
                .where(isUnchecked())
                .orderBy(ONLINE_GROUP.ID)
                .forUpdate()
                .skipLocked()
                .fetch(group -> new UncheckedGroup(
                        group.value1(),
                        group.value2(),
                        new ListingName(
                                group.value3(), group.value4(), group.value5(), AmountUnit.valueOf(group.value6()), 1),
                        group.value7()));
    }

    public Map<Long, List<GroupedListing>> findGroupedListings(Collection<Long> groupIds) {
        return dslContext
                .select(ONLINE_LISTING.GROUP_ID, ONLINE_LISTING.NAME, latestPrice(), ONLINE_LISTING.PARSED_PACK)
                .from(ONLINE_LISTING)
                .where(ONLINE_LISTING.GROUP_ID.in(groupIds))
                .and(ONLINE_LISTING.EXCLUDED_REASON.isNull())
                .fetchGroups(
                        ONLINE_LISTING.GROUP_ID,
                        listing -> new GroupedListing(
                                listing.value2(),
                                BigDecimal.valueOf(listing.value3())
                                        .divide(BigDecimal.valueOf(listing.value4()), 2, RoundingMode.HALF_UP)));
    }

    private static Field<Integer> latestPrice() {
        return field(select(ONLINE_PRICE.SALE_PRICE)
                .from(ONLINE_PRICE)
                .where(ONLINE_PRICE.LISTING_ID.eq(ONLINE_LISTING.ID))
                .orderBy(ONLINE_PRICE.PRICE_DATE.desc())
                .limit(1));
    }

    public List<SizedProduct> findSizedProducts() {
        return dslContext
                .select(
                        PRODUCT.ID,
                        PRODUCT.ITEM_ID,
                        PRODUCT.CLEAN_NAME,
                        coalesce(PRODUCT.PIECE_AMOUNT, PRODUCT.AMOUNT.div(PRODUCT.PACK_COUNT)),
                        coalesce(PRODUCT.PIECE_UNIT, PRODUCT.AMOUNT_UNIT),
                        PRODUCT.PACK_COUNT)
                .from(PRODUCT)
                .where(PRODUCT.RETIRED.isFalse(), PRODUCT.AMOUNT.isNotNull())
                .orderBy(PRODUCT.ID)
                .fetch(product -> new SizedProduct(
                        product.value1(),
                        product.value2(),
                        product.value3(),
                        product.value4().setScale(2, RoundingMode.HALF_UP),
                        AmountUnit.valueOf(product.value5()),
                        product.value6()));
    }

    public List<WaitingGroup> findWaitingPage(Boolean approvable, ListingCountCursor after, int limit) {
        return selectWaitingGroups()
                .where(isWorthChecking(), isApprovable(approvable), isAfter(after))
                .orderBy(ONLINE_GROUP.LISTING_COUNT.desc(), ONLINE_GROUP.ID)
                .limit(limit)
                .fetch(Records.mapping(WaitingGroup::new));
    }

    public int countWaiting(Boolean approvable) {
        return dslContext.fetchCount(ONLINE_GROUP, isWorthChecking().and(isApprovable(approvable)));
    }

    // 배치가 잠근 묶음을 기다리면 서로 기다리다가 한쪽이 취소될 수 있어서 빼고 돌려준다.
    public List<WaitingGroup> findApprovableForUpdate(Collection<Long> groupIds) {
        return selectWaitingGroups()
                .where(ONLINE_GROUP.ID.in(groupIds), ONLINE_GROUP.STATUS.eq(WAITING), isApprovable(true))
                .orderBy(ONLINE_GROUP.ID)
                .forUpdate()
                .skipLocked()
                .fetch(Records.mapping(WaitingGroup::new));
    }

    public Optional<WaitingGroup> findWaiting(long groupId) {
        return selectWaitingGroups()
                .where(ONLINE_GROUP.ID.eq(groupId), ONLINE_GROUP.STATUS.eq(WAITING))
                .fetchOptional(Records.mapping(WaitingGroup::new));
    }

    public Optional<Long> findItemId(long groupId) {
        return dslContext
                .select(ONLINE_GROUP.ITEM_ID)
                .from(ONLINE_GROUP)
                .where(ONLINE_GROUP.ID.eq(groupId))
                .fetchOptional(ONLINE_GROUP.ITEM_ID);
    }

    public Optional<String> findStatus(long groupId) {
        return dslContext
                .select(ONLINE_GROUP.STATUS)
                .from(ONLINE_GROUP)
                .where(ONLINE_GROUP.ID.eq(groupId))
                .fetchOptional(ONLINE_GROUP.STATUS);
    }

    public List<Listing> findListingsWithPrice(long groupId) {
        return dslContext
                .select(
                        ONLINE_LISTING.ID.cast(String.class),
                        ONLINE_LISTING.NAME,
                        ONLINE_LISTING.PARSED_PACK,
                        latestPrice(),
                        field(ONLINE_LISTING.EXCLUDED_REASON.isNull()))
                .from(ONLINE_LISTING)
                .where(ONLINE_LISTING.GROUP_ID.eq(groupId))
                .orderBy(ONLINE_LISTING.ID)
                .fetch(Records.mapping(Listing::new));
    }

    public Set<Long> findListingIds(long groupId) {
        return dslContext
                .select(ONLINE_LISTING.ID)
                .from(ONLINE_LISTING)
                .where(ONLINE_LISTING.GROUP_ID.eq(groupId))
                .fetchSet(ONLINE_LISTING.ID);
    }

    public List<Product> findActiveProducts(long itemId) {
        return dslContext
                .select(PRODUCT.ID, PRODUCT.NAME)
                .from(PRODUCT)
                .where(PRODUCT.ITEM_ID.eq(itemId), PRODUCT.RETIRED.isFalse())
                .orderBy(PRODUCT.NAME)
                .fetch(Records.mapping(Product::new));
    }

    private SelectJoinStep<Record7<Long, Long, String, BigDecimal, String, Integer, String>> selectWaitingGroups() {
        return dslContext
                .select(
                        ONLINE_GROUP.ID,
                        ONLINE_GROUP.ITEM_ID,
                        ONLINE_GROUP.NAME,
                        ONLINE_GROUP.AMOUNT,
                        ONLINE_GROUP.UNIT,
                        ONLINE_GROUP.LISTING_COUNT,
                        ONLINE_GROUP.WAITING_REASON)
                .from(ONLINE_GROUP);
    }

    // 관리자가 되돌린 묶음과 이미 있는 상품에 연결할 수 있는 묶음은 판매글이 5개보다 적어도 보여 준다.
    private static Condition isWorthChecking() {
        return ONLINE_GROUP
                .STATUS
                .eq(WAITING)
                .and(ONLINE_GROUP
                        .LISTING_COUNT
                        .ge(WaitingReason.MIN_LISTINGS)
                        .or(ONLINE_GROUP.WAITING_REASON.in(
                                WaitingReason.REOPENED.name(), WaitingReason.NO_PIECE_SIZE.name())));
    }

    private static Condition isUnchecked() {
        return ONLINE_GROUP.STATUS.eq(WAITING).and(ONLINE_GROUP.WAITING_REASON.isNull());
    }

    private static Condition isApprovable(Boolean approvable) {
        if (approvable == null) {
            return noCondition();
        }
        String needsApproval = WaitingReason.NEEDS_APPROVAL.name();
        if (approvable) {
            return ONLINE_GROUP.WAITING_REASON.eq(needsApproval);
        }
        return ONLINE_GROUP.WAITING_REASON.isDistinctFrom(needsApproval);
    }

    private static Condition isAfter(ListingCountCursor cursor) {
        if (cursor == null) {
            return noCondition();
        }
        return ONLINE_GROUP
                .LISTING_COUNT
                .lt(cursor.listingCount())
                .or(ONLINE_GROUP.LISTING_COUNT.eq(cursor.listingCount()).and(ONLINE_GROUP.ID.gt(cursor.groupId())));
    }

    public record WaitingGroup(
            long id, long itemId, String name, BigDecimal amount, String unit, int listingCount, String waitingReason) {

        public String size() {
            return AmountUnit.valueOf(unit).label(amount);
        }
    }

    /** 판매글 수가 같은 묶음이 많아서 번호까지 봐야 빠지거나 겹치지 않는다. */
    public record ListingCountCursor(int listingCount, long groupId) {}

    public record UnreadListing(long id, String name, List<String> itemCodes) {}

    public record UncheckedGroup(long id, long itemId, ListingName name, int listingCount) {}
}
