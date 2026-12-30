package com.ganeum.source.repository.query;

import static com.ganeum.global.jooq.Tables.ITEM;
import static com.ganeum.global.jooq.Tables.ITEM_SOURCE_CODE;
import static com.ganeum.global.jooq.Tables.KOSIS_INDEX;
import static com.ganeum.global.jooq.Tables.PRODUCT;
import static com.ganeum.global.jooq.Tables.PRODUCT_REFERENCE;

import com.ganeum.global.region.Region;
import com.ganeum.source.reference.ProductTrend.ProductUnitPrice;
import com.ganeum.source.reference.ReferenceScope;
import com.ganeum.source.reference.TrendPoint;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.jooq.Records;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class TrendSampleQueryRepository {

    private static final String KAMIS = "KAMIS";
    private static final String KOSIS = "KOSIS";

    private final DSLContext dslContext;

    public Map<Long, List<ProductUnitPrice>> findKamisProductPrices(ReferenceScope scope, LocalDate from) {
        return dslContext
                .select(
                        PRODUCT.ITEM_ID,
                        PRODUCT_REFERENCE.PRODUCT_ID,
                        PRODUCT_REFERENCE.AS_OF,
                        PRODUCT_REFERENCE.UNIT_PRICE)
                .from(PRODUCT_REFERENCE)
                .join(PRODUCT)
                .on(PRODUCT.ID.eq(PRODUCT_REFERENCE.PRODUCT_ID))
                .join(ITEM)
                .on(ITEM.ID.eq(PRODUCT.ITEM_ID))
                .where(PRODUCT_REFERENCE.SOURCE.eq(KAMIS), PRODUCT_REFERENCE.AS_OF.ge(from))
                .and(PRODUCT_REFERENCE.REGION_CODE.eq(Region.NATIONAL.getCode()))
                .and(PRODUCT_REFERENCE.UNIT_PRICE.isNotNull())
                .and(PRODUCT.RETIRED.isFalse())
                .and(ITEM.TREND_SOURCE.eq(KAMIS))
                .and(ITEM.KAMIS_PRODUCT_RULE.isNotNull())
                .and(ScopeConditions.includes(scope, ITEM.ID))
                .fetchGroups(
                        PRODUCT.ITEM_ID,
                        reference -> new ProductUnitPrice(
                                reference.get(PRODUCT_REFERENCE.PRODUCT_ID),
                                reference.get(PRODUCT_REFERENCE.AS_OF),
                                reference.get(PRODUCT_REFERENCE.UNIT_PRICE)));
    }

    public List<TrendPoint> findKosisIndexes(ReferenceScope scope, String tableId) {
        return dslContext
                .select(ITEM.ID, KOSIS_INDEX.MONTH, KOSIS_INDEX.VALUE)
                .from(ITEM)
                .join(ITEM_SOURCE_CODE)
                .on(ITEM_SOURCE_CODE.ITEM_ID.eq(ITEM.ID), ITEM_SOURCE_CODE.SOURCE.eq(KOSIS))
                .join(KOSIS_INDEX)
                .on(KOSIS_INDEX.ITEM_CODE.eq(ITEM_SOURCE_CODE.CODE), KOSIS_INDEX.TABLE_ID.eq(tableId))
                .where(ITEM.TREND_SOURCE.eq(KOSIS), ITEM.RETIRED.isFalse())
                .and(ScopeConditions.includes(scope, ITEM.ID))
                .fetch(Records.mapping(TrendPoint::new));
    }
}
