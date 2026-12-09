package com.ganeum.catalog.repository.query;

import static com.ganeum.global.jooq.Tables.CATEGORY;
import static com.ganeum.global.jooq.Tables.ITEM;
import static com.ganeum.global.jooq.Tables.ITEM_ALIAS;
import static com.ganeum.global.jooq.Tables.PRODUCT;

import com.ganeum.catalog.search.SearchableItem;
import com.ganeum.catalog.search.SearchableProduct;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.jooq.Records;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class CatalogSearchQueryRepository {

    private final DSLContext dslContext;

    public List<SearchableItem> findActiveItems() {
        Map<Long, List<String>> aliasesByItemId = dslContext
                .select(ITEM_ALIAS.ITEM_ID, ITEM_ALIAS.ALIAS)
                .from(ITEM_ALIAS)
                .fetchGroups(ITEM_ALIAS.ITEM_ID, ITEM_ALIAS.ALIAS);
        return dslContext
                .select(ITEM.ID, ITEM.CATEGORY_ID, ITEM.DISPLAY_NAME, ITEM.ICON_KEY)
                .from(ITEM)
                .join(CATEGORY)
                .on(CATEGORY.ID.eq(ITEM.CATEGORY_ID))
                .where(ITEM.RETIRED.isFalse(), CATEGORY.RETIRED.isFalse())
                .orderBy(ITEM.ID)
                .fetch(Records.mapping((itemId, categoryId, name, iconKey) -> new SearchableItem(
                        itemId, categoryId, name, iconKey, aliasesByItemId.getOrDefault(itemId, List.of()))));
    }

    public List<SearchableProduct> findActiveProducts() {
        return dslContext
                .select(PRODUCT.ID, PRODUCT.ITEM_ID, PRODUCT.NAME, PRODUCT.SPEC_LABEL)
                .from(PRODUCT)
                .join(ITEM)
                .on(ITEM.ID.eq(PRODUCT.ITEM_ID))
                .join(CATEGORY)
                .on(CATEGORY.ID.eq(ITEM.CATEGORY_ID))
                .where(PRODUCT.RETIRED.isFalse(), ITEM.RETIRED.isFalse(), CATEGORY.RETIRED.isFalse())
                .orderBy(PRODUCT.ID)
                .fetch(Records.mapping(SearchableProduct::new));
    }
}
