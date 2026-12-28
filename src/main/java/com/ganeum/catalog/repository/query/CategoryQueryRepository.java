package com.ganeum.catalog.repository.query;

import static com.ganeum.global.jooq.Tables.CATEGORY;
import static com.ganeum.global.jooq.Tables.ITEM;

import com.ganeum.catalog.dto.AdminCategoryListResponse.CategorySummary;
import com.ganeum.catalog.dto.CategoryResponse;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.jooq.Records;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class CategoryQueryRepository {

    private final DSLContext dslContext;

    public List<CategoryResponse> findActiveWithItemCount() {
        return dslContext
                .select(CATEGORY.ID, CATEGORY.NAME, CATEGORY.CHIP_ORDER, DSL.count(ITEM.ID))
                .from(CATEGORY)
                .leftJoin(ITEM)
                .on(ITEM.CATEGORY_ID.eq(CATEGORY.ID), ITEM.RETIRED.isFalse())
                .where(CATEGORY.RETIRED.isFalse())
                .groupBy(CATEGORY.ID, CATEGORY.NAME, CATEGORY.CHIP_ORDER)
                .orderBy(CATEGORY.CHIP_ORDER)
                .fetch(Records.mapping(CategoryResponse::new));
    }

    public List<CategorySummary> findAllWithItemCount() {
        return dslContext
                .select(
                        CATEGORY.ID,
                        CATEGORY.NAME,
                        CATEGORY.CHIP_ORDER,
                        CATEGORY.JUDGE_SOURCE,
                        CATEGORY.RETIRED,
                        DSL.count(ITEM.ID))
                .from(CATEGORY)
                .leftJoin(ITEM)
                .on(ITEM.CATEGORY_ID.eq(CATEGORY.ID), ITEM.RETIRED.isFalse())
                .groupBy(CATEGORY.ID)
                .orderBy(CATEGORY.CHIP_ORDER, CATEGORY.ID)
                .fetch(Records.mapping(CategorySummary::new));
    }
}
