package com.ganeum.source;

import static com.ganeum.global.jooq.Tables.CHAMGAGYEOK_PRICE;
import static com.ganeum.global.jooq.Tables.CHAMGAGYEOK_STORE;
import static com.ganeum.global.jooq.Tables.KAMIS_PRICE;
import static com.ganeum.global.jooq.Tables.ONLINE_LISTING;
import static com.ganeum.global.jooq.Tables.ONLINE_PRICE;
import static com.ganeum.global.jooq.Tables.PRODUCT_SOURCE_CODE;

import com.ganeum.catalog.ProductSource;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.jooq.DSLContext;

public final class SourcePriceFixture {

    private static final long FETCH_ID = 1L;

    private SourcePriceFixture() {}

    public static void link(DSLContext dslContext, long productId, ProductSource source, String code, String grade) {
        dslContext
                .insertInto(PRODUCT_SOURCE_CODE)
                .set(PRODUCT_SOURCE_CODE.PRODUCT_ID, productId)
                .set(PRODUCT_SOURCE_CODE.SOURCE, source.name())
                .set(PRODUCT_SOURCE_CODE.CODE, code)
                .set(PRODUCT_SOURCE_CODE.GRADE, grade)
                .execute();
    }

    public static void saveStores(DSLContext dslContext, long firstEntpId, int count, String sidoCode) {
        for (long entpId = firstEntpId; entpId < firstEntpId + count; entpId++) {
            dslContext
                    .insertInto(CHAMGAGYEOK_STORE)
                    .set(CHAMGAGYEOK_STORE.ENTP_ID, entpId)
                    .set(CHAMGAGYEOK_STORE.NAME, "매장 " + entpId)
                    .set(CHAMGAGYEOK_STORE.SIDO_CODE, sidoCode)
                    .set(CHAMGAGYEOK_STORE.SOURCE_FETCH_ID, FETCH_ID)
                    .set(CHAMGAGYEOK_STORE.UPDATED_AT, LocalDateTime.of(2026, 12, 1, 0, 0))
                    .execute();
        }
    }

    public static void saveStorePrices(
            DSLContext dslContext, long goodId, LocalDate surveyDate, long firstEntpId, int... prices) {
        for (int index = 0; index < prices.length; index++) {
            saveStorePrice(dslContext, goodId, surveyDate, firstEntpId + index, prices[index], false, false);
        }
    }

    public static void saveStorePrice(
            DSLContext dslContext,
            long goodId,
            LocalDate surveyDate,
            long entpId,
            int price,
            boolean discounted,
            boolean plusOne) {
        dslContext
                .insertInto(CHAMGAGYEOK_PRICE)
                .set(CHAMGAGYEOK_PRICE.SOURCE_FETCH_ID, FETCH_ID)
                .set(CHAMGAGYEOK_PRICE.SURVEY_DATE, surveyDate)
                .set(CHAMGAGYEOK_PRICE.GOOD_ID, goodId)
                .set(CHAMGAGYEOK_PRICE.ENTP_ID, entpId)
                .set(CHAMGAGYEOK_PRICE.PRICE, price)
                .set(CHAMGAGYEOK_PRICE.DISCOUNTED, discounted)
                .set(CHAMGAGYEOK_PRICE.PLUS_ONE, plusOne)
                .execute();
    }

    public static void saveListing(DSLContext dslContext, long listingId, long groupId, int packCount) {
        dslContext
                .insertInto(ONLINE_LISTING)
                .set(ONLINE_LISTING.ID, listingId)
                .set(ONLINE_LISTING.PI, listingId)
                .set(ONLINE_LISTING.NAME, "판매글 " + listingId)
                .set(ONLINE_LISTING.PARSED_PACK, packCount)
                .set(ONLINE_LISTING.GROUP_ID, groupId)
                .set(ONLINE_LISTING.FIRST_SEEN, LocalDate.of(2026, 12, 31))
                .set(ONLINE_LISTING.LAST_SEEN, LocalDate.of(2026, 12, 31))
                .execute();
    }

    public static void saveListingPrice(DSLContext dslContext, long listingId, LocalDate priceDate, int salePrice) {
        dslContext
                .insertInto(ONLINE_PRICE)
                .set(ONLINE_PRICE.LISTING_ID, listingId)
                .set(ONLINE_PRICE.PRICE_DATE, priceDate)
                .set(ONLINE_PRICE.SALE_PRICE, salePrice)
                .set(ONLINE_PRICE.DISCOUNT_PRICE, salePrice / 2)
                .set(ONLINE_PRICE.SOURCE_FETCH_ID, FETCH_ID)
                .execute();
        dslContext
                .update(ONLINE_LISTING)
                .set(ONLINE_LISTING.FIRST_SEEN, priceDate)
                .where(ONLINE_LISTING.ID.eq(listingId), ONLINE_LISTING.FIRST_SEEN.gt(priceDate))
                .execute();
    }

    public static void saveKamisPrice(
            DSLContext dslContext,
            LocalDate surveyDate,
            KamisVariety variety,
            String regionCode,
            String marketCode,
            int price) {
        String[] codes = variety.code().split("-");
        dslContext
                .insertInto(KAMIS_PRICE)
                .set(KAMIS_PRICE.SOURCE_FETCH_ID, FETCH_ID)
                .set(KAMIS_PRICE.SURVEY_DATE, surveyDate)
                .set(KAMIS_PRICE.CATEGORY_CODE, codes[0])
                .set(KAMIS_PRICE.ITEM_CODE, codes[1])
                .set(KAMIS_PRICE.ITEM_NAME, "품목")
                .set(KAMIS_PRICE.VARIETY_CODE, codes[2])
                .set(KAMIS_PRICE.VARIETY_NAME, variety.name())
                .set(
                        KAMIS_PRICE.GRADE_CODE,
                        Integer.toHexString(Math.abs(variety.grade().hashCode()) % 4096))
                .set(KAMIS_PRICE.GRADE_NAME, variety.grade())
                .set(KAMIS_PRICE.REGION_CODE, regionCode)
                .set(KAMIS_PRICE.REGION_NAME, "지역")
                .set(KAMIS_PRICE.MARKET_CODE, marketCode)
                .set(KAMIS_PRICE.MARKET_NAME, "시장")
                .set(KAMIS_PRICE.UNIT_SIZE, BigDecimal.valueOf(variety.unitSize()))
                .set(KAMIS_PRICE.UNIT, variety.unit())
                .set(KAMIS_PRICE.PRICE, price)
                .execute();
    }

    public record KamisVariety(String code, String name, String grade, int unitSize, String unit) {}
}
