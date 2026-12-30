package com.ganeum.source.repository.query;

import static com.ganeum.global.jooq.Tables.ITEM;
import static com.ganeum.global.jooq.Tables.ITEM_SOURCE_CODE;
import static com.ganeum.global.jooq.Tables.KAMIS_PRICE;
import static com.ganeum.global.jooq.Tables.PRODUCT;
import static com.ganeum.global.jooq.Tables.PRODUCT_SOURCE_CODE;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.jooq.Records;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class KamisProductQueryRepository {

    private static final String KAMIS = "KAMIS";

    private final DSLContext dslContext;

    public List<KamisItemCode> findItemCodes() {
        return dslContext
                .select(
                        ITEM.ID,
                        ITEM.DISPLAY_NAME,
                        ITEM.KAMIS_PRODUCT_RULE,
                        ITEM_SOURCE_CODE.CODE,
                        ITEM_SOURCE_CODE.EXCLUDED_VARIETIES)
                .from(ITEM)
                .join(ITEM_SOURCE_CODE)
                .on(ITEM_SOURCE_CODE.ITEM_ID.eq(ITEM.ID))
                .where(ITEM.KAMIS_PRODUCT_RULE.isNotNull(), ITEM.RETIRED.isFalse(), ITEM_SOURCE_CODE.SOURCE.eq(KAMIS))
                .orderBy(ITEM.ID, ITEM_SOURCE_CODE.CODE)
                .fetch(Records.mapping(KamisItemCode::new));
    }

    public List<KamisVariety> findVarieties(Collection<String> kamisItemCodes) {
        return dslContext
                .selectDistinct(
                        KAMIS_PRICE.CATEGORY_CODE,
                        KAMIS_PRICE.ITEM_CODE,
                        KAMIS_PRICE.VARIETY_CODE,
                        KAMIS_PRICE.VARIETY_NAME,
                        KAMIS_PRICE.GRADE_NAME,
                        KAMIS_PRICE.UNIT_SIZE,
                        KAMIS_PRICE.UNIT)
                .from(KAMIS_PRICE)
                .where(KAMIS_PRICE.ITEM_CODE.in(kamisItemCodes))
                .orderBy(KAMIS_PRICE.ITEM_CODE, KAMIS_PRICE.VARIETY_CODE, KAMIS_PRICE.GRADE_NAME)
                .fetch(Records.mapping(KamisVariety::new));
    }

    public Set<LinkedVariety> findLinkedVarieties() {
        return dslContext
                .select(PRODUCT_SOURCE_CODE.CODE, PRODUCT_SOURCE_CODE.GRADE)
                .from(PRODUCT_SOURCE_CODE)
                .where(PRODUCT_SOURCE_CODE.SOURCE.eq(KAMIS))
                .fetchSet(Records.mapping(LinkedVariety::new));
    }

    public Map<String, Long> findProductIdsBySourceKey(String sourceKeyPrefix) {
        return dslContext
                .select(PRODUCT.SOURCE_KEY, PRODUCT.ID)
                .from(PRODUCT)
                .where(PRODUCT.SOURCE_KEY.startsWith(sourceKeyPrefix))
                .fetchMap(PRODUCT.SOURCE_KEY, PRODUCT.ID);
    }

    /** @param code 부류-품목(500-4301) 또는 부류-품목-품종(600-611-03) */
    public record KamisItemCode(long itemId, String itemName, String rule, String code, String excludedVarieties) {}

    public record LinkedVariety(String code, String grade) {}

    public record KamisVariety(
            String categoryCode,
            String itemCode,
            String varietyCode,
            String varietyName,
            String gradeName,
            BigDecimal unitSize,
            String unit) {}
}
