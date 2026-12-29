package com.ganeum.source.repository.query;

import static com.ganeum.global.jooq.Tables.CHAMGAGYEOK_GOOD;
import static com.ganeum.global.jooq.Tables.CHAMGAGYEOK_PRICE;
import static com.ganeum.global.jooq.Tables.CHAMGAGYEOK_STORE;
import static org.jooq.impl.DSL.exists;
import static org.jooq.impl.DSL.field;
import static org.jooq.impl.DSL.max;
import static org.jooq.impl.DSL.select;
import static org.jooq.impl.DSL.selectOne;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record3;
import org.jooq.Records;
import org.jooq.Result;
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

    public List<ListedProduct> findListedProducts() {
        return dslContext
                .select(
                        CHAMGAGYEOK_GOOD.GOOD_ID,
                        CHAMGAGYEOK_GOOD.NAME,
                        CHAMGAGYEOK_GOOD.SUB_CLASS_CODE,
                        CHAMGAGYEOK_GOOD.AMOUNT,
                        CHAMGAGYEOK_GOOD.AMOUNT_UNIT)
                .from(CHAMGAGYEOK_GOOD)
                .where(CHAMGAGYEOK_GOOD.SOURCE_FETCH_ID.eq(
                        select(max(CHAMGAGYEOK_GOOD.SOURCE_FETCH_ID)).from(CHAMGAGYEOK_GOOD)))
                .orderBy(CHAMGAGYEOK_GOOD.GOOD_ID)
                .fetch(Records.mapping(ListedProduct::new));
    }

    /** 이름이 같은 상품이 둘이면 어느 쪽인지 정할 수 없어서 뺀다. */
    public Map<String, Long> findGoodIdsByName() {
        Map<String, Long> goodIds = new HashMap<>();
        dslContext
                .select(CHAMGAGYEOK_GOOD.NAME, CHAMGAGYEOK_GOOD.GOOD_ID)
                .from(CHAMGAGYEOK_GOOD)
                .fetchGroups(CHAMGAGYEOK_GOOD.NAME, CHAMGAGYEOK_GOOD.GOOD_ID)
                .forEach((name, sameNameIds) -> {
                    if (sameNameIds.size() == 1) {
                        goodIds.put(name, sameNameIds.getFirst());
                    }
                });
        return goodIds;
    }

    /** 이름이 같은 매장 가운데 아무 번호나 고르면 다른 매장에 가격이 쌓인다. */
    public Map<String, Long> findEntpIdsByName() {
        Field<Boolean> hasPrice = field(exists(selectOne()
                        .from(CHAMGAGYEOK_PRICE)
                        .where(CHAMGAGYEOK_PRICE.ENTP_ID.eq(CHAMGAGYEOK_STORE.ENTP_ID))))
                .as("has_price");
        Map<String, Result<Record3<String, Long, Boolean>>> storesByName = dslContext
                .select(CHAMGAGYEOK_STORE.NAME, CHAMGAGYEOK_STORE.ENTP_ID, hasPrice)
                .from(CHAMGAGYEOK_STORE)
                .fetchGroups(CHAMGAGYEOK_STORE.NAME);
        Map<String, Long> entpIds = new HashMap<>();
        storesByName.forEach((name, stores) -> {
            List<Long> candidates = stores.getValues(CHAMGAGYEOK_STORE.ENTP_ID);
            if (candidates.size() > 1) {
                candidates = stores.stream()
                        .filter(store -> store.get(hasPrice))
                        .map(store -> store.get(CHAMGAGYEOK_STORE.ENTP_ID))
                        .toList();
            }
            if (candidates.size() == 1) {
                entpIds.put(name, candidates.getFirst());
            }
        });
        return entpIds;
    }

    public record ListedProduct(long goodId, String name, String subClassCode, BigDecimal amount, String amountUnit) {}
}
