package com.ganeum.catalog;

import static com.ganeum.global.jooq.Tables.CATALOG_VERSION;
import static com.ganeum.global.jooq.Tables.ITEM_JUDGE_BAND;
import static com.ganeum.global.jooq.Tables.ITEM_REFERENCE;
import static com.ganeum.global.jooq.Tables.ITEM_TREND_POINT;
import static com.ganeum.global.jooq.Tables.PRODUCT_REFERENCE;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.jooq.DSLContext;

public final class ReferenceFixture {

    private static final LocalDateTime COMPUTED_AT = LocalDateTime.of(2026, 12, 30, 0, 0);

    private ReferenceFixture() {}

    public static void saveCatalogVersion(DSLContext dslContext) {
        dslContext
                .insertInto(CATALOG_VERSION)
                .set(CATALOG_VERSION.VERSION, "8e47df3")
                .set(CATALOG_VERSION.ITEM_COUNT, 235)
                .set(CATALOG_VERSION.PRODUCT_COUNT, 587)
                .set(CATALOG_VERSION.CREATED_AT, COMPUTED_AT)
                .execute();
    }

    public static void saveStoreReference(
            DSLContext dslContext, long productId, LocalDate asOf, int price, String unitPrice, int storeCount) {
        saveProductReference(
                dslContext, productId, ProductSource.CHAMGAGYEOK, asOf, price, unitPrice, "STORES", storeCount);
    }

    public static void saveOnlineReference(
            DSLContext dslContext, long productId, LocalDate asOf, int price, String unitPrice, int postCount) {
        saveProductReference(dslContext, productId, ProductSource.ONLINE, asOf, price, unitPrice, "POSTS", postCount);
    }

    public static void saveProductReference(
            DSLContext dslContext,
            long productId,
            ProductSource source,
            LocalDate asOf,
            int price,
            String unitPrice,
            String sampleKind,
            int sampleCount) {
        BigDecimal savedUnitPrice = null;
        if (unitPrice != null) {
            savedUnitPrice = new BigDecimal(unitPrice);
        }
        dslContext
                .insertInto(PRODUCT_REFERENCE)
                .set(PRODUCT_REFERENCE.PRODUCT_ID, productId)
                .set(PRODUCT_REFERENCE.SOURCE, source.name())
                .set(PRODUCT_REFERENCE.REGION_CODE, "NATIONAL")
                .set(PRODUCT_REFERENCE.AS_OF, asOf)
                .set(PRODUCT_REFERENCE.BASIS_KIND, "MEDIAN")
                .set(PRODUCT_REFERENCE.PRICE, price)
                .set(PRODUCT_REFERENCE.UNIT_PRICE, savedUnitPrice)
                .set(PRODUCT_REFERENCE.MIN_PRICE, price - 100)
                .set(PRODUCT_REFERENCE.MAX_PRICE, price + 100)
                .set(PRODUCT_REFERENCE.SAMPLE_KIND, sampleKind)
                .set(PRODUCT_REFERENCE.SAMPLE_COUNT, sampleCount)
                .set(PRODUCT_REFERENCE.FEW_SAMPLES, sampleCount < 30)
                .set(PRODUCT_REFERENCE.COMPUTED_AT, COMPUTED_AT)
                .execute();
    }

    public static void saveItemPrice(DSLContext dslContext, long itemId, LocalDate asOf, String unitPrice) {
        saveItemPrice(dslContext, itemId, "NATIONAL", asOf, unitPrice);
    }

    public static void saveItemPrice(
            DSLContext dslContext, long itemId, String regionCode, LocalDate asOf, String unitPrice) {
        dslContext
                .insertInto(ITEM_REFERENCE)
                .set(ITEM_REFERENCE.ITEM_ID, itemId)
                .set(ITEM_REFERENCE.KIND, "PRICE")
                .set(ITEM_REFERENCE.SOURCE, "KAMIS")
                .set(ITEM_REFERENCE.REGION_CODE, regionCode)
                .set(ITEM_REFERENCE.AS_OF, asOf)
                .set(ITEM_REFERENCE.PRICE, new BigDecimal(unitPrice).intValue())
                .set(ITEM_REFERENCE.UNIT_PRICE, new BigDecimal(unitPrice))
                .set(ITEM_REFERENCE.SAMPLE_KIND, "MARKETS")
                .set(ITEM_REFERENCE.SAMPLE_COUNT, 50)
                .set(ITEM_REFERENCE.COMPUTED_AT, COMPUTED_AT)
                .execute();
    }

    public static void saveItemRange(
            DSLContext dslContext, long itemId, ProductSource source, LocalDate asOf, String low, String high) {
        dslContext
                .insertInto(ITEM_REFERENCE)
                .set(ITEM_REFERENCE.ITEM_ID, itemId)
                .set(ITEM_REFERENCE.KIND, "RANGE")
                .set(ITEM_REFERENCE.SOURCE, source.name())
                .set(ITEM_REFERENCE.REGION_CODE, "NATIONAL")
                .set(ITEM_REFERENCE.AS_OF, asOf)
                .set(ITEM_REFERENCE.LOW_UNIT_PRICE, new BigDecimal(low))
                .set(ITEM_REFERENCE.HIGH_UNIT_PRICE, new BigDecimal(high))
                .set(ITEM_REFERENCE.SAMPLE_KIND, "PRODUCTS")
                .set(ITEM_REFERENCE.SAMPLE_COUNT, 7)
                .set(ITEM_REFERENCE.COMPUTED_AT, COMPUTED_AT)
                .execute();
    }

    public static void saveJudgeBand(DSLContext dslContext, long itemId, ProductSource source, String percent) {
        dslContext
                .insertInto(ITEM_JUDGE_BAND)
                .set(ITEM_JUDGE_BAND.ITEM_ID, itemId)
                .set(ITEM_JUDGE_BAND.SOURCE, source.name())
                .set(ITEM_JUDGE_BAND.BAND_PCT, new BigDecimal(percent))
                .set(ITEM_JUDGE_BAND.SAMPLE_COUNT, 100)
                .set(ITEM_JUDGE_BAND.COMPUTED_AT, COMPUTED_AT)
                .execute();
    }

    public static void saveTrendPoint(
            DSLContext dslContext, long itemId, String source, LocalDate pointDate, String value) {
        dslContext
                .insertInto(ITEM_TREND_POINT)
                .set(ITEM_TREND_POINT.ITEM_ID, itemId)
                .set(ITEM_TREND_POINT.SOURCE, source)
                .set(ITEM_TREND_POINT.REGION_CODE, "NATIONAL")
                .set(ITEM_TREND_POINT.POINT_DATE, pointDate)
                .set(ITEM_TREND_POINT.VALUE, new BigDecimal(value))
                .execute();
    }
}
