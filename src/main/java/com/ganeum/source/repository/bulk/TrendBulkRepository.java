package com.ganeum.source.repository.bulk;

import static com.ganeum.global.jooq.Tables.ITEM_TREND_POINT;

import com.ganeum.global.jooq.tables.records.ItemTrendPointRecord;
import com.ganeum.global.region.Region;
import com.ganeum.source.reference.TrendPoint;
import com.ganeum.source.reference.TrendSeries;
import com.ganeum.source.reference.TrendSource;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Repository
@RequiredArgsConstructor
public class TrendBulkRepository {

    private static final int BATCH_SIZE = 1000;

    private final DSLContext dslContext;

    public boolean hasPointAt(TrendSource source, LocalDate pointDate) {
        return dslContext.fetchExists(
                ITEM_TREND_POINT, ITEM_TREND_POINT.SOURCE.eq(source.name()), ITEM_TREND_POINT.POINT_DATE.eq(pointDate));
    }

    @Transactional
    public void replace(List<TrendSeries> trends) {
        for (TrendSeries series : trends) {
            dslContext
                    .deleteFrom(ITEM_TREND_POINT)
                    .where(ITEM_TREND_POINT.SOURCE.eq(series.source().name()))
                    .and(ITEM_TREND_POINT.ITEM_ID.in(series.itemIds()))
                    .and(ITEM_TREND_POINT.POINT_DATE.between(series.from(), series.to()))
                    .execute();
            insert(series);
        }
    }

    // 커밋 직후에 부르면 이미 끝난 트랜잭션에 들어가 저장되지 않으므로 새로 시작한다.
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void replaceAfterItemChange(long itemId, List<TrendSeries> trends) {
        dslContext
                .deleteFrom(ITEM_TREND_POINT)
                .where(ITEM_TREND_POINT.ITEM_ID.eq(itemId))
                .execute();
        replace(trends);
    }

    private void insert(TrendSeries series) {
        List<ItemTrendPointRecord> points = series.points().stream()
                .map(point -> toRecord(series.source(), point))
                .toList();
        for (int start = 0; start < points.size(); start += BATCH_SIZE) {
            dslContext
                    .insertInto(ITEM_TREND_POINT)
                    .set(points.subList(start, Math.min(start + BATCH_SIZE, points.size())))
                    .execute();
        }
    }

    private static ItemTrendPointRecord toRecord(TrendSource source, TrendPoint point) {
        ItemTrendPointRecord record = new ItemTrendPointRecord();
        record.setItemId(point.itemId());
        record.setSource(source.name());
        record.setRegionCode(Region.NATIONAL.getCode());
        record.setPointDate(point.date());
        record.setValue(point.value());
        return record;
    }
}
