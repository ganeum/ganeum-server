package com.ganeum.source.repository.query;

import static com.ganeum.global.jooq.Tables.CHAMGAGYEOK_PRICE;
import static com.ganeum.global.jooq.Tables.ITEM;
import static com.ganeum.global.jooq.Tables.PRODUCT;
import static com.ganeum.global.jooq.Tables.PRODUCT_REFERENCE;
import static com.ganeum.global.jooq.Tables.PRODUCT_SOURCE_CODE;
import static org.jooq.impl.DSL.avg;
import static org.jooq.impl.DSL.count;
import static org.jooq.impl.DSL.ln;
import static org.jooq.impl.DSL.max;

import com.ganeum.catalog.ProductSource;
import com.ganeum.global.jooq.tables.ChamgagyeokPrice;
import com.ganeum.global.region.Region;
import com.ganeum.source.reference.ReferenceScope;
import com.ganeum.source.reference.StorePriceIndex;
import com.ganeum.source.reference.StorePriceIndex.ProductPriceChange;
import com.ganeum.source.reference.TrendSource;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record1;
import org.jooq.impl.SQLDataType;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class StoreTrendQueryRepository {

    private final DSLContext dslContext;

    public Set<Long> findItemIds(ReferenceScope scope) {
        return dslContext
                .select(ITEM.ID)
                .from(ITEM)
                .where(ITEM.TREND_SOURCE.eq(TrendSource.CHAMGAGYEOK.name()), ITEM.RETIRED.isFalse())
                .and(ScopeConditions.includes(scope, ITEM.ID))
                .fetchSet(ITEM.ID);
    }

    // 매장이 덜 올라온 조사를 빼려고 기준가를 만든 조사일만 쓴다.
    public List<LocalDate> findSurveyDatesOfLastYear() {
        return dslContext
                .select(max(PRODUCT_REFERENCE.AS_OF))
                .from(PRODUCT_REFERENCE)
                .where(isNationalStorePrice())
                .fetchOptional(Record1::value1)
                .map(lastDate -> dslContext
                        .selectDistinct(PRODUCT_REFERENCE.AS_OF)
                        .from(PRODUCT_REFERENCE)
                        .where(isNationalStorePrice())
                        .and(PRODUCT_REFERENCE.AS_OF.ge(
                                lastDate.withDayOfMonth(1).minusYears(1)))
                        .orderBy(PRODUCT_REFERENCE.AS_OF)
                        .fetch(PRODUCT_REFERENCE.AS_OF))
                .orElse(List.of());
    }

    public Map<Long, List<ProductPriceChange>> findChanges(ReferenceScope scope, LocalDate from, LocalDate to) {
        ChamgagyeokPrice before = CHAMGAGYEOK_PRICE.as("before_price");
        ChamgagyeokPrice after = CHAMGAGYEOK_PRICE.as("after_price");
        Field<BigDecimal> logRatio = avg(ln(after.PRICE).sub(ln(before.PRICE)));
        return dslContext
                .select(PRODUCT.ITEM_ID, PRODUCT.ID, logRatio)
                .from(ITEM)
                .join(PRODUCT)
                .on(PRODUCT.ITEM_ID.eq(ITEM.ID))
                .join(PRODUCT_SOURCE_CODE)
                .on(PRODUCT_SOURCE_CODE.PRODUCT_ID.eq(PRODUCT.ID))
                .and(PRODUCT_SOURCE_CODE.SOURCE.eq(ProductSource.CHAMGAGYEOK.name()))
                .join(after)
                .on(after.GOOD_ID.eq(PRODUCT_SOURCE_CODE.CODE.cast(SQLDataType.BIGINT)))
                .join(before)
                .on(before.GOOD_ID.eq(after.GOOD_ID), before.ENTP_ID.eq(after.ENTP_ID))
                .where(ITEM.TREND_SOURCE.eq(TrendSource.CHAMGAGYEOK.name()), ITEM.RETIRED.isFalse())
                .and(PRODUCT.RETIRED.isFalse())
                .and(ScopeConditions.includes(scope, ITEM.ID))
                .and(isRegularPriceOf(before, from))
                .and(isRegularPriceOf(after, to))
                .groupBy(PRODUCT.ITEM_ID, PRODUCT.ID)
                .having(count().ge(StorePriceIndex.MIN_STORES))
                .fetchGroups(
                        PRODUCT.ITEM_ID,
                        change -> new ProductPriceChange(
                                change.get(PRODUCT.ID),
                                from,
                                to,
                                change.get(logRatio).doubleValue()));
    }

    private static Condition isNationalStorePrice() {
        return PRODUCT_REFERENCE
                .SOURCE
                .eq(ProductSource.CHAMGAGYEOK.name())
                .and(PRODUCT_REFERENCE.REGION_CODE.eq(Region.NATIONAL.getCode()));
    }

    private static Condition isRegularPriceOf(ChamgagyeokPrice price, LocalDate surveyDate) {
        return price.SURVEY_DATE.eq(surveyDate).and(price.DISCOUNTED.isFalse()).and(price.PLUS_ONE.isFalse());
    }
}
