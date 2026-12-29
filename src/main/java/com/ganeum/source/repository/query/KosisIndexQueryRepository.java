package com.ganeum.source.repository.query;

import static com.ganeum.global.jooq.Tables.ITEM_SOURCE_CODE;
import static com.ganeum.global.jooq.Tables.KOSIS_INDEX;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.notExists;
import static org.jooq.impl.DSL.selectOne;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.jooq.Record1;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class KosisIndexQueryRepository {

    private static final String KOSIS = "KOSIS";

    private final DSLContext dslContext;

    public Optional<LocalDate> findLatestMonth(String tableId) {
        return dslContext
                .select(max(KOSIS_INDEX.MONTH))
                .from(KOSIS_INDEX)
                .where(KOSIS_INDEX.TABLE_ID.eq(tableId))
                .fetchOptional(Record1::value1);
    }

    public List<String> findCodesWithoutSameName(String tableId) {
        return dslContext
                .selectDistinct(ITEM_SOURCE_CODE.CODE)
                .from(ITEM_SOURCE_CODE)
                .where(ITEM_SOURCE_CODE.SOURCE.eq(KOSIS))
                .and(notExists(selectOne()
                        .from(KOSIS_INDEX)
                        .where(KOSIS_INDEX.TABLE_ID.eq(tableId))
                        .and(KOSIS_INDEX.ITEM_CODE.eq(ITEM_SOURCE_CODE.CODE))
                        .and(KOSIS_INDEX.ITEM_NAME.eq(ITEM_SOURCE_CODE.NOTE))))
                .fetch(ITEM_SOURCE_CODE.CODE);
    }
}
