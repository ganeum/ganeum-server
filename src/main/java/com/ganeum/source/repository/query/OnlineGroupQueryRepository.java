package com.ganeum.source.repository.query;

import static com.ganeum.global.jooq.Tables.ITEM;
import static com.ganeum.global.jooq.Tables.ITEM_ALIAS;
import static com.ganeum.global.jooq.Tables.ITEM_SOURCE_CODE;
import static com.ganeum.global.jooq.Tables.ONLINE_GROUP;
import static com.ganeum.global.jooq.Tables.ONLINE_LISTING;
import static com.ganeum.global.jooq.Tables.ONLINE_LISTING_ITEM;
import static com.ganeum.global.jooq.Tables.ONLINE_PRICE;
import static com.ganeum.global.jooq.Tables.PRODUCT;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.select;

import com.ganeum.catalog.AmountUnit;
import com.ganeum.source.online.GroupedListing;
import com.ganeum.source.online.ItemCandidate;
import com.ganeum.source.online.ListingName;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.jooq.Field;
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

    public List<UncheckedGroup> findUncheckedGroups() {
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
                .where(ONLINE_GROUP.STATUS.eq(WAITING))
                .and(ONLINE_GROUP.WAITING_REASON.isNull())
                .orderBy(ONLINE_GROUP.ID)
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
                        PRODUCT.AMOUNT,
                        PRODUCT.AMOUNT_UNIT,
                        PRODUCT.PACK_COUNT)
                .from(PRODUCT)
                .where(PRODUCT.RETIRED.isFalse(), PRODUCT.AMOUNT.isNotNull())
                .orderBy(PRODUCT.ID)
                .fetch(product -> new SizedProduct(
                        product.value1(),
                        product.value2(),
                        product.value3(),
                        product.value4().divide(BigDecimal.valueOf(product.value6()), 2, RoundingMode.HALF_UP),
                        AmountUnit.valueOf(product.value5())));
    }

    public record UnreadListing(long id, String name, List<String> itemCodes) {}

    public record UncheckedGroup(long id, long itemId, ListingName name, int listingCount) {}

    /** @param amount 전체 용량이 아니라 한 개 용량 */
    public record SizedProduct(long id, long itemId, String cleanName, BigDecimal amount, AmountUnit unit) {}
}
