package com.ganeum.catalog.repository.query;

import static com.ganeum.global.jooq.Tables.ITEM;
import static com.ganeum.global.jooq.Tables.PRODUCT;

import com.ganeum.catalog.dto.ItemResponse;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Record8;
import org.jooq.Records;
import org.jooq.SelectConditionStep;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class ItemQueryRepository {

    private final DSLContext dslContext;

    public List<ItemResponse> findPage(Long categoryId, long afterId, int limit) {
        Condition inCategory = DSL.noCondition();
        if (categoryId != null) {
            inCategory = ITEM.CATEGORY_ID.eq(categoryId);
        }
        return selectActiveItems()
                .and(ITEM.ID.gt(afterId))
                .and(inCategory)
                .orderBy(ITEM.ID)
                .limit(limit)
                .fetch(Records.mapping(ItemResponse::new));
    }

    public Optional<ItemResponse> findItem(long itemId) {
        return selectActiveItems().and(ITEM.ID.eq(itemId)).fetchOptional(Records.mapping(ItemResponse::new));
    }

    private SelectConditionStep<Record8<Long, String, Long, String, String, String, String, Integer>>
            selectActiveItems() {
        Field<Integer> productCount = DSL.field(
                DSL.selectCount().from(PRODUCT).where(PRODUCT.ITEM_ID.eq(ITEM.ID), PRODUCT.RETIRED.isFalse()));
        return dslContext
                .select(
                        ITEM.ID,
                        ITEM.DISPLAY_NAME,
                        ITEM.CATEGORY_ID,
                        ITEM.ICON_KEY,
                        ITEM.JUDGE_SOURCE,
                        ITEM.COMPARE_LABEL,
                        ITEM.STANDARD_PACK,
                        productCount)
                .from(ITEM)
                .where(ITEM.RETIRED.isFalse());
    }
}
