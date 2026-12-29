package com.ganeum.source.repository.query;

import static com.ganeum.global.jooq.Tables.ITEM_SOURCE_CODE;
import static com.ganeum.global.jooq.Tables.KOSIS_INDEX;
import static org.jooq.impl.DSL.notExists;
import static org.jooq.impl.DSL.selectOne;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class KosisIndexQueryRepository {

    private static final String KOSIS = "KOSIS";

    private final DSLContext dslContext;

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
