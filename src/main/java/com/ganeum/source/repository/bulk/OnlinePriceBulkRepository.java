package com.ganeum.source.repository.bulk;

import static com.ganeum.global.jooq.Tables.ONLINE_LISTING;
import static com.ganeum.global.jooq.Tables.ONLINE_LISTING_ITEM;
import static com.ganeum.global.jooq.Tables.ONLINE_PRICE;
import static org.jooq.impl.DSL.excluded;
import static org.jooq.impl.DSL.greatest;
import static org.jooq.impl.DSL.least;

import com.ganeum.global.jooq.tables.records.OnlineListingItemRecord;
import com.ganeum.global.jooq.tables.records.OnlineListingRecord;
import com.ganeum.global.jooq.tables.records.OnlinePriceRecord;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

@Repository
@RequiredArgsConstructor
public class OnlinePriceBulkRepository {

    private final DSLContext dslContext;

    @Transactional
    public int addPrices(long fetchId, LocalDate priceDate, List<ListingPrice> prices) {
        saveListings(priceDate, prices);
        Map<ListingKey, Long> listingIds = findListingIds(prices);
        saveListingItems(priceDate, prices, listingIds);
        return insertMissingPrices(fetchId, priceDate, prices, listingIds);
    }

    // 과거 날짜를 나중에 넣어도 결과가 같아야 한다.
    private void saveListings(LocalDate priceDate, List<ListingPrice> prices) {
        List<OnlineListingRecord> records = prices.stream()
                .map(price -> {
                    OnlineListingRecord record = new OnlineListingRecord();
                    record.setPi(price.pi());
                    record.setName(price.name());
                    record.setFirstSeen(priceDate);
                    record.setLastSeen(priceDate);
                    return record;
                })
                .toList();
        dslContext
                .insertInto(ONLINE_LISTING)
                .set(records)
                .onDuplicateKeyUpdate()
                .set(ONLINE_LISTING.FIRST_SEEN, least(ONLINE_LISTING.FIRST_SEEN, excluded(ONLINE_LISTING.FIRST_SEEN)))
                .set(ONLINE_LISTING.LAST_SEEN, greatest(ONLINE_LISTING.LAST_SEEN, excluded(ONLINE_LISTING.LAST_SEEN)))
                .execute();
    }

    private Map<ListingKey, Long> findListingIds(List<ListingPrice> prices) {
        Map<ListingKey, Long> listingIds = new HashMap<>();
        dslContext
                .select(ONLINE_LISTING.ID, ONLINE_LISTING.PI, ONLINE_LISTING.NAME)
                .from(ONLINE_LISTING)
                .where(ONLINE_LISTING.PI.in(
                        prices.stream().map(ListingPrice::pi).distinct().toList()))
                .forEach(listing ->
                        listingIds.put(new ListingKey(listing.value2(), listing.value3()), listing.value1()));
        return listingIds;
    }

    private void saveListingItems(LocalDate priceDate, List<ListingPrice> prices, Map<ListingKey, Long> listingIds) {
        List<OnlineListingItemRecord> records = new ArrayList<>(prices.size());
        for (ListingPrice price : prices) {
            for (String itemCode : price.itemCodes()) {
                OnlineListingItemRecord record = new OnlineListingItemRecord();
                record.setListingId(listingIds.get(price.key()));
                record.setItemCode(itemCode);
                record.setFirstSeen(priceDate);
                records.add(record);
            }
        }
        dslContext
                .insertInto(ONLINE_LISTING_ITEM)
                .set(records)
                .onDuplicateKeyUpdate()
                .set(
                        ONLINE_LISTING_ITEM.FIRST_SEEN,
                        least(ONLINE_LISTING_ITEM.FIRST_SEEN, excluded(ONLINE_LISTING_ITEM.FIRST_SEEN)))
                .execute();
    }

    private int insertMissingPrices(
            long fetchId, LocalDate priceDate, List<ListingPrice> prices, Map<ListingKey, Long> listingIds) {
        Set<Long> savedListingIds = dslContext
                .select(ONLINE_PRICE.LISTING_ID)
                .from(ONLINE_PRICE)
                .where(ONLINE_PRICE.PRICE_DATE.eq(priceDate))
                .and(ONLINE_PRICE.LISTING_ID.in(prices.stream()
                        .map(price -> listingIds.get(price.key()))
                        .toList()))
                .fetchSet(ONLINE_PRICE.LISTING_ID);
        List<OnlinePriceRecord> records = prices.stream()
                .filter(price -> !savedListingIds.contains(listingIds.get(price.key())))
                .map(price -> new OnlinePriceRecord(
                        listingIds.get(price.key()), priceDate, price.salePrice(), price.discountPrice(), fetchId))
                .toList();
        if (!records.isEmpty()) {
            dslContext.insertInto(ONLINE_PRICE).set(records).execute();
        }
        return records.size();
    }

    public record ListingPrice(long pi, String name, int salePrice, int discountPrice, List<String> itemCodes) {

        private ListingKey key() {
            return new ListingKey(pi, name);
        }
    }

    private record ListingKey(long pi, String name) {}
}
