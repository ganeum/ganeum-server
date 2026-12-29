package com.ganeum.catalog.repository.query;

import static com.ganeum.global.jooq.Tables.ITEM;
import static com.ganeum.global.jooq.Tables.ITEM_ALIAS;
import static com.ganeum.global.jooq.Tables.ITEM_SOURCE_CODE;
import static com.ganeum.global.jooq.Tables.PRODUCT;

import com.ganeum.catalog.dto.AdminItemListResponse.ItemSummary;
import com.ganeum.catalog.dto.AdminItemResponse;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Records;
import org.jooq.impl.DSL;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class AdminItemQueryRepository {

    private final DSLContext dslContext;

    public List<ItemSummary> findPage(long afterId, int limit) {
        Field<Integer> productCount = DSL.field(
                DSL.selectCount().from(PRODUCT).where(PRODUCT.ITEM_ID.eq(ITEM.ID), PRODUCT.RETIRED.isFalse()));
        var fetchedItems = dslContext
                .select(
                        ITEM.ID,
                        ITEM.DISPLAY_NAME,
                        ITEM.CATEGORY_ID,
                        ITEM.ICON_KEY,
                        ITEM.JUDGE_SOURCE,
                        ITEM.COMPARE_LABEL,
                        productCount,
                        ITEM.RETIRED)
                .from(ITEM)
                .where(ITEM.ID.gt(afterId))
                .orderBy(ITEM.ID)
                .limit(limit)
                .fetch();
        Map<Long, List<String>> aliasesByItemId = dslContext
                .select(ITEM_ALIAS.ITEM_ID, ITEM_ALIAS.ALIAS)
                .from(ITEM_ALIAS)
                .where(ITEM_ALIAS.ITEM_ID.in(fetchedItems.getValues(ITEM.ID)))
                .orderBy(ITEM_ALIAS.ID)
                .fetchGroups(ITEM_ALIAS.ITEM_ID, ITEM_ALIAS.ALIAS);
        return fetchedItems.map(Records.mapping(
                (id, name, categoryId, iconKey, judgeSource, compareUnit, activeProductCount, retired) ->
                        new ItemSummary(
                                id,
                                name,
                                categoryId,
                                iconKey,
                                judgeSource,
                                compareUnit,
                                activeProductCount,
                                retired,
                                aliasesByItemId.getOrDefault(id, List.of()))));
    }

    public Optional<AdminItemResponse> findItem(long itemId) {
        List<AdminItemResponse.Alias> aliases = dslContext
                .select(ITEM_ALIAS.ID, ITEM_ALIAS.ALIAS)
                .from(ITEM_ALIAS)
                .where(ITEM_ALIAS.ITEM_ID.eq(itemId))
                .orderBy(ITEM_ALIAS.ID)
                .fetch(Records.mapping(AdminItemResponse.Alias::new));
        List<AdminItemResponse.SourceCode> sourceCodes = dslContext
                .select(
                        ITEM_SOURCE_CODE.ID,
                        ITEM_SOURCE_CODE.SOURCE,
                        ITEM_SOURCE_CODE.CODE,
                        ITEM_SOURCE_CODE.NOTE,
                        ITEM_SOURCE_CODE.EXCLUDED_VARIETIES)
                .from(ITEM_SOURCE_CODE)
                .where(ITEM_SOURCE_CODE.ITEM_ID.eq(itemId))
                .orderBy(ITEM_SOURCE_CODE.ID)
                .fetch(Records.mapping(AdminItemResponse.SourceCode::new));
        return dslContext
                .select(
                        ITEM.ID,
                        ITEM.CATEGORY_ID,
                        ITEM.SOURCE_NAME,
                        ITEM.DISPLAY_NAME,
                        ITEM.JUDGE_SOURCE,
                        DSL.row(ITEM.COMPARE_AMOUNT, ITEM.COMPARE_UNIT, ITEM.COMPARE_LABEL)
                                .mapping(AdminItemResponse.Compare::new),
                        ITEM.STANDARD_PACK,
                        ITEM.ICON_KEY,
                        ITEM.TREND_SOURCE,
                        ITEM.RETIRED)
                .from(ITEM)
                .where(ITEM.ID.eq(itemId))
                .fetchOptional(Records.mapping(
                        (id,
                                categoryId,
                                sourceName,
                                name,
                                judgeSource,
                                compare,
                                standardPack,
                                iconKey,
                                trendSource,
                                retired) -> new AdminItemResponse(
                                id,
                                categoryId,
                                sourceName,
                                name,
                                judgeSource,
                                compare,
                                standardPack,
                                iconKey,
                                trendSource,
                                retired,
                                aliases,
                                sourceCodes)));
    }
}
