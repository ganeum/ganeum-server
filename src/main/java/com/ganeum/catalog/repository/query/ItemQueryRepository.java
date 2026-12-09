package com.ganeum.catalog.repository.query;

import static com.ganeum.global.jooq.Tables.ITEM;
import static com.ganeum.global.jooq.Tables.PRODUCT;

import com.ganeum.catalog.dto.ItemResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Records;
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
                .where(ITEM.RETIRED.isFalse(), ITEM.ID.gt(afterId), inCategory)
                .orderBy(ITEM.ID)
                .limit(limit)
                .fetch(Records.mapping(ItemResponse::new));
    }
}
