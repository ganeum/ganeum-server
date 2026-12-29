package com.ganeum.source.repository.query;

import static com.ganeum.global.jooq.Tables.CHAMGAGYEOK_GOOD;

import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ChamgagyeokQueryRepository {

    private final DSLContext dslContext;

    /** 목록에서 빠진 상품이 앞에 있으면 조사한 날도 가격이 없는 날로 잘못 본다. */
    public List<Long> findGoodIds() {
        return dslContext
                .select(CHAMGAGYEOK_GOOD.GOOD_ID)
                .from(CHAMGAGYEOK_GOOD)
                .orderBy(CHAMGAGYEOK_GOOD.SOURCE_FETCH_ID.desc(), CHAMGAGYEOK_GOOD.GOOD_ID)
                .fetch(CHAMGAGYEOK_GOOD.GOOD_ID);
    }
}
