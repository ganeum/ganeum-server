package com.ganeum.source.repository.query;

import static com.ganeum.global.jooq.Tables.ITEM_REFERENCE;
import static com.ganeum.global.jooq.Tables.ITEM_TREND_POINT;
import static org.jooq.impl.DSL.max;

import java.time.LocalDate;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.jooq.Record1;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class LatestReferenceDateQueryRepository {

    private final DSLContext dslContext;

    public Optional<LocalDate> find(String source) {
        return dslContext
                .select(max(ITEM_REFERENCE.AS_OF))
                .from(ITEM_REFERENCE)
                .where(ITEM_REFERENCE.SOURCE.eq(source))
                .fetchOptional(Record1::value1)
                .or(() -> findTrendDate(source));
    }

    private Optional<LocalDate> findTrendDate(String source) {
        return dslContext
                .select(max(ITEM_TREND_POINT.POINT_DATE))
                .from(ITEM_TREND_POINT)
                .where(ITEM_TREND_POINT.SOURCE.eq(source))
                .fetchOptional(Record1::value1);
    }
}
