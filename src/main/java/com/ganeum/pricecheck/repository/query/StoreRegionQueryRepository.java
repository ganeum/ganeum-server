package com.ganeum.pricecheck.repository.query;

import static com.ganeum.global.jooq.Tables.CHAMGAGYEOK_STORE;

import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class StoreRegionQueryRepository {

    private final DSLContext dslContext;

    public Set<String> findSidoCodes() {
        return dslContext
                .selectDistinct(CHAMGAGYEOK_STORE.SIDO_CODE)
                .from(CHAMGAGYEOK_STORE)
                .where(CHAMGAGYEOK_STORE.SIDO_CODE.isNotNull())
                .fetchSet(CHAMGAGYEOK_STORE.SIDO_CODE);
    }
}
