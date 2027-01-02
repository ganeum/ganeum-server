package com.ganeum.pricecheck.repository.query;

import static com.ganeum.global.jooq.Tables.PRICE_CHECK;

import java.util.Optional;
import lombok.RequiredArgsConstructor;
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

    public record SavedResult(long id, long accountId, String result) {}
}
