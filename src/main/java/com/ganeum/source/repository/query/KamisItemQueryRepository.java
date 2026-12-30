package com.ganeum.source.repository.query;

import static com.ganeum.global.jooq.Tables.ITEM;
import static com.ganeum.global.jooq.Tables.ITEM_SOURCE_CODE;

import com.ganeum.source.reference.ReferenceScope;
import java.math.BigDecimal;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.jooq.Records;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class KamisItemQueryRepository {

    private static final String KAMIS = "KAMIS";

    private final DSLContext dslContext;

    public List<KamisItemLink> findPricedByItem(ReferenceScope scope) {
        return dslContext
                .select(
                        ITEM.ID,
                        ITEM_SOURCE_CODE.CODE,
                        ITEM_SOURCE_CODE.EXCLUDED_VARIETIES,
                        ITEM.COMPARE_AMOUNT,
                        ITEM.COMPARE_UNIT)
                .from(ITEM_SOURCE_CODE)
                .join(ITEM)
                .on(ITEM.ID.eq(ITEM_SOURCE_CODE.ITEM_ID))
                .where(ITEM_SOURCE_CODE.SOURCE.eq(KAMIS), ITEM.RETIRED.isFalse())
                .and(ITEM.JUDGE_SOURCE.eq(KAMIS))
                .and(ITEM.KAMIS_PRODUCT_RULE.isNull())
                .and(ScopeConditions.includes(scope, ITEM.ID))
                .orderBy(ITEM.ID, ITEM_SOURCE_CODE.CODE)
                .fetch(Records.mapping(KamisItemLink::new));
    }

    public record KamisItemLink(
            long itemId, String code, String excludedVarieties, BigDecimal compareAmount, String compareUnit) {}
}
