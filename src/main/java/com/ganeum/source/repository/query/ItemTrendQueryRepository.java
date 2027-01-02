package com.ganeum.source.repository.query;

import static com.ganeum.global.jooq.Tables.ITEM;
import static com.ganeum.global.jooq.Tables.ITEM_TREND_POINT;
import static com.ganeum.global.jooq.Tables.PRODUCT;
import static com.ganeum.global.jooq.Tables.PRODUCT_REFERENCE;
import static org.jooq.impl.DSL.exists;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.selectCount;
import static org.jooq.impl.DSL.selectOne;

import com.ganeum.global.region.Region;
import com.ganeum.source.dto.TrendResponse.Point;
import com.ganeum.source.reference.StorePriceIndex;
import com.ganeum.source.reference.TrendSource;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record1;
import org.jooq.Records;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ItemTrendQueryRepository {

    private final DSLContext dslContext;

    public Optional<TrendItem> findItem(long itemId) {
        return dslContext
                .select(
                        ITEM.ID,
                        ITEM.DISPLAY_NAME,
                        ITEM.COMPARE_LABEL,
                        ITEM.TREND_SOURCE,
                        field(exists(selectOne()
                                .from(PRODUCT)
                                .where(PRODUCT.ITEM_ID.eq(ITEM.ID), PRODUCT.RETIRED.isFalse()))))
                .from(ITEM)
                .where(ITEM.ID.eq(itemId), ITEM.RETIRED.isFalse())
                .fetchOptional(Records.mapping(TrendItem::new));
    }

    public Optional<LocalDate> findLastDate(TrendItem item) {
        return dslContext
                .select(max(ITEM_TREND_POINT.POINT_DATE))
                .from(ITEM_TREND_POINT)
                .where(isNationalTrendOf(item))
                .fetchOptional(Record1::value1);
    }

    public List<Point> findPoints(TrendItem item, LocalDate from) {
        return dslContext
                .select(ITEM_TREND_POINT.POINT_DATE, ITEM_TREND_POINT.VALUE)
                .from(ITEM_TREND_POINT)
                .where(isNationalTrendOf(item))
                .and(ITEM_TREND_POINT.POINT_DATE.ge(from))
                .orderBy(ITEM_TREND_POINT.POINT_DATE)
                .fetch(Records.mapping(Point::new));
    }

    // 지수를 만들 때와 매장 수 기준이 같아야 한다.
    public int countIndexedProducts(long itemId, LocalDate from) {
        Field<Integer> surveyCount = field(selectCount()
                .from(PRODUCT_REFERENCE)
                .where(PRODUCT_REFERENCE.PRODUCT_ID.eq(PRODUCT.ID))
                .and(PRODUCT_REFERENCE.SOURCE.eq(TrendSource.CHAMGAGYEOK.name()))
                .and(PRODUCT_REFERENCE.REGION_CODE.eq(Region.NATIONAL.getCode()))
                .and(PRODUCT_REFERENCE.SAMPLE_COUNT.ge(StorePriceIndex.MIN_STORES))
                .and(PRODUCT_REFERENCE.AS_OF.ge(from)));
        return dslContext.fetchCount(PRODUCT, PRODUCT.ITEM_ID.eq(itemId), PRODUCT.RETIRED.isFalse(), surveyCount.ge(2));
    }

    private static Condition isNationalTrendOf(TrendItem item) {
        return ITEM_TREND_POINT
                .ITEM_ID
                .eq(item.id())
                .and(ITEM_TREND_POINT.SOURCE.eq(item.trendSource()))
                .and(ITEM_TREND_POINT.REGION_CODE.eq(Region.NATIONAL.getCode()));
    }

    public record TrendItem(long id, String name, String compareLabel, String trendSource, boolean hasProducts) {

        public boolean isIndex() {
            return trendSource.equals(TrendSource.KOSIS.name()) || isStoreIndex();
        }

        public boolean isStoreIndex() {
            return trendSource.equals(TrendSource.CHAMGAGYEOK.name());
        }
    }
}
