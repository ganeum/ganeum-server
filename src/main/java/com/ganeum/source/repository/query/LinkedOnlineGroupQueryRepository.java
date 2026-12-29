package com.ganeum.source.repository.query;

import static com.ganeum.global.jooq.Tables.ONLINE_GROUP;
import static com.ganeum.global.jooq.Tables.PRODUCT;
import static com.ganeum.global.jooq.Tables.PRODUCT_SOURCE_CODE;
import static org.jooq.impl.DSL.noCondition;

import com.ganeum.catalog.AmountUnit;
import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record;
import org.jooq.Records;
import org.jooq.TableOnConditionStep;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class LinkedOnlineGroupQueryRepository {

    private static final String ONLINE = "ONLINE";

    // 묶음 번호를 문자열로 바꿔 비교하면 묶음의 기본 키로 찾지 못한다.
    private static final Field<Long> LINKED_GROUP_ID = PRODUCT_SOURCE_CODE.CODE.cast(Long.class);

    private final DSLContext dslContext;

    public List<LinkedGroup> findPage(String query, long beforeLinkId, int limit) {
        return select(isNamedLike(query).and(isLinkedBefore(beforeLinkId)), limit);
    }

    public int count(String query) {
        return dslContext
                .selectCount()
                .from(links())
                .where(isOnline(), isNamedLike(query))
                .fetchSingle()
                .value1();
    }

    public Optional<LinkedGroup> find(long groupId) {
        return select(PRODUCT_SOURCE_CODE.CODE.eq(String.valueOf(groupId)), 1).stream()
                .findFirst();
    }

    private List<LinkedGroup> select(Condition condition, int limit) {
        return dslContext
                .select(
                        PRODUCT_SOURCE_CODE.ID,
                        ONLINE_GROUP.ID,
                        ONLINE_GROUP.ITEM_ID,
                        ONLINE_GROUP.NAME,
                        ONLINE_GROUP.AMOUNT,
                        ONLINE_GROUP.UNIT,
                        ONLINE_GROUP.LISTING_COUNT,
                        PRODUCT.ID,
                        PRODUCT.NAME)
                .from(links())
                .where(isOnline(), condition)
                .orderBy(PRODUCT_SOURCE_CODE.ID.desc())
                .limit(limit)
                .fetch(Records.mapping(LinkedGroup::new));
    }

    private static TableOnConditionStep<Record> links() {
        return PRODUCT_SOURCE_CODE
                .join(ONLINE_GROUP)
                .on(ONLINE_GROUP.ID.eq(LINKED_GROUP_ID))
                .join(PRODUCT)
                .on(PRODUCT.ID.eq(PRODUCT_SOURCE_CODE.PRODUCT_ID));
    }

    private static Condition isOnline() {
        return PRODUCT_SOURCE_CODE.SOURCE.eq(ONLINE);
    }

    private static Condition isLinkedBefore(long linkId) {
        if (linkId == 0) {
            return noCondition();
        }
        return PRODUCT_SOURCE_CODE.ID.lt(linkId);
    }

    private static Condition isNamedLike(String query) {
        if (query.isBlank()) {
            return noCondition();
        }
        return ONLINE_GROUP.NAME.contains(query.strip()).or(PRODUCT.NAME.contains(query.strip()));
    }

    public record LinkedGroup(
            long linkId,
            long id,
            long itemId,
            String name,
            BigDecimal amount,
            String unit,
            int listingCount,
            long productId,
            String productName) {

        public String size() {
            return AmountUnit.valueOf(unit).label(amount);
        }
    }
}
