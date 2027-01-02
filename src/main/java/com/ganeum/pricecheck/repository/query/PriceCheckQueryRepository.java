package com.ganeum.pricecheck.repository.query;

import static com.ganeum.global.jooq.Tables.ITEM;
import static com.ganeum.global.jooq.Tables.PRICE_CHECK;
import static com.ganeum.global.jooq.Tables.PRODUCT;
import static org.jooq.impl.DSL.noCondition;

import com.ganeum.pricecheck.judgment.Verdict;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.JSON;
import org.jooq.Records;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class PriceCheckQueryRepository {

    private final DSLContext dslContext;

    public Optional<SavedResult> findResult(long priceCheckId) {
        return dslContext
                .select(PRICE_CHECK.ID, PRICE_CHECK.ACCOUNT_ID, PRICE_CHECK.RESULT.convertFrom(JSON::data))
                .from(PRICE_CHECK)
                .where(PRICE_CHECK.ID.eq(priceCheckId))
                .fetchOptional(Records.mapping(SavedResult::new));
    }

    public List<SavedPriceCheck> findPage(long accountId, long beforeId, int limit) {
        Condition afterLastItem = noCondition();
        if (beforeId > 0) {
            afterLastItem = PRICE_CHECK.ID.lt(beforeId);
        }
        return dslContext
                .select(
                        PRICE_CHECK.ID,
                        ITEM.ID,
                        ITEM.DISPLAY_NAME,
                        ITEM.ICON_KEY,
                        ITEM.COMPARE_UNIT,
                        ITEM.COMPARE_LABEL,
                        PRODUCT.NAME,
                        PRICE_CHECK.SIZE_AMOUNT,
                        PRICE_CHECK.SIZE_UNIT,
                        PRICE_CHECK.QUANTITY,
                        PRICE_CHECK.INPUT_PRICE,
                        PRICE_CHECK.VERDICT.convertFrom(Verdict::valueOf),
                        PRICE_CHECK.CREATED_AT.convertFrom(createdAt -> createdAt.toInstant(ZoneOffset.UTC)))
                .from(PRICE_CHECK)
                .join(ITEM)
                .on(ITEM.ID.eq(PRICE_CHECK.ITEM_ID))
                .leftJoin(PRODUCT)
                .on(PRODUCT.ID.eq(PRICE_CHECK.PRODUCT_ID))
                .where(PRICE_CHECK.ACCOUNT_ID.eq(accountId))
                .and(afterLastItem)
                .orderBy(PRICE_CHECK.ID.desc())
                .limit(limit)
                .fetch(Records.mapping(SavedPriceCheck::new));
    }

    public record SavedPriceCheck(
            long id,
            long itemId,
            String itemName,
            String iconKey,
            String compareUnit,
            String compareLabel,
            String productName,
            BigDecimal sizeAmount,
            String sizeUnit,
            int quantity,
            int price,
            Verdict verdict,
            Instant createdAt) {}

    public record SavedResult(long id, long accountId, String result) {}
}
