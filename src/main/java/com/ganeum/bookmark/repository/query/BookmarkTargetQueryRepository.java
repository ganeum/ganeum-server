package com.ganeum.bookmark.repository.query;

import static com.ganeum.global.jooq.Tables.CATEGORY;
import static com.ganeum.global.jooq.Tables.ITEM;
import static com.ganeum.global.jooq.Tables.PRODUCT;

import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.jooq.DSLContext;
import org.jooq.Records;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class BookmarkTargetQueryRepository {

    private final DSLContext dslContext;

    public Optional<BookmarkItemTarget> findActiveItem(long itemId) {
        return dslContext
                .select(ITEM.ID, ITEM.DISPLAY_NAME, ITEM.ICON_KEY, ITEM.COMPARE_UNIT, ITEM.COMPARE_LABEL)
                .from(ITEM)
                .join(CATEGORY)
                .on(CATEGORY.ID.eq(ITEM.CATEGORY_ID))
                .where(ITEM.ID.eq(itemId), ITEM.RETIRED.isFalse(), CATEGORY.RETIRED.isFalse())
                .fetchOptional(Records.mapping(BookmarkItemTarget::new));
    }

    public Optional<BookmarkProductTarget> findActiveProduct(long productId) {
        return dslContext
                .select(
                        PRODUCT.ID,
                        PRODUCT.NAME,
                        PRODUCT.AMOUNT,
                        PRODUCT.AMOUNT_UNIT,
                        ITEM.ID,
                        ITEM.DISPLAY_NAME,
                        ITEM.ICON_KEY)
                .from(PRODUCT)
                .join(ITEM)
                .on(ITEM.ID.eq(PRODUCT.ITEM_ID))
                .join(CATEGORY)
                .on(CATEGORY.ID.eq(ITEM.CATEGORY_ID))
                .where(
                        PRODUCT.ID.eq(productId),
                        PRODUCT.RETIRED.isFalse(),
                        ITEM.RETIRED.isFalse(),
                        CATEGORY.RETIRED.isFalse())
                .fetchOptional(Records.mapping(BookmarkProductTarget::new));
    }
}
