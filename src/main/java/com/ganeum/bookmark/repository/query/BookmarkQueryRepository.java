package com.ganeum.bookmark.repository.query;

import static com.ganeum.global.jooq.Tables.BOOKMARK_ITEM;
import static com.ganeum.global.jooq.Tables.BOOKMARK_PRODUCT;
import static com.ganeum.global.jooq.Tables.CATEGORY;
import static com.ganeum.global.jooq.Tables.ITEM;
import static com.ganeum.global.jooq.Tables.PRODUCT;

import com.ganeum.bookmark.dto.BookmarkCursor;
import com.ganeum.bookmark.dto.BookmarkType;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.jooq.Condition;
import org.jooq.DSLContext;
import org.jooq.Field;
import org.jooq.Records;
import org.jooq.impl.DSL;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Repository;

@Repository
@RequiredArgsConstructor
public class BookmarkQueryRepository {

    // UNION 결과는 첫 SELECT의 칼럼 이름을 따르므로, 정렬에 쓰는 칼럼은 첫 SELECT에서 이 이름으로 붙인다.
    private static final String TYPE = "type";
    private static final String BOOKMARK_ID = "bookmark_id";
    private static final String CREATED_AT = "created_at";

    private final DSLContext dslContext;

    public List<BookmarkDetail> findPage(long accountId, @Nullable BookmarkCursor after, int limit) {
        var itemBookmarks = dslContext
                .select(
                        DSL.inline(BookmarkType.ITEM.name()).as(TYPE),
                        BOOKMARK_ITEM.ID.as(BOOKMARK_ID),
                        ITEM.ID,
                        ITEM.DISPLAY_NAME,
                        ITEM.ICON_KEY,
                        ITEM.COMPARE_UNIT,
                        ITEM.COMPARE_LABEL,
                        DSL.castNull(PRODUCT.ID),
                        DSL.castNull(PRODUCT.NAME),
                        BOOKMARK_ITEM.SIZE_AMOUNT,
                        BOOKMARK_ITEM.SIZE_UNIT,
                        BOOKMARK_ITEM.QUANTITY,
                        DSL.field(DSL.condition(ITEM.RETIRED).or(CATEGORY.RETIRED)),
                        BOOKMARK_ITEM.CREATED_AT.as(CREATED_AT))
                .from(BOOKMARK_ITEM)
                .join(ITEM)
                .on(ITEM.ID.eq(BOOKMARK_ITEM.ITEM_ID))
                .join(CATEGORY)
                .on(CATEGORY.ID.eq(ITEM.CATEGORY_ID))
                .where(
                        BOOKMARK_ITEM.ACCOUNT_ID.eq(accountId),
                        afterCursor(after, BOOKMARK_ITEM.CREATED_AT, BookmarkType.ITEM, BOOKMARK_ITEM.ID));
        var productBookmarks = dslContext
                .select(
                        DSL.inline(BookmarkType.PRODUCT.name()),
                        BOOKMARK_PRODUCT.ID,
                        ITEM.ID,
                        ITEM.DISPLAY_NAME,
                        ITEM.ICON_KEY,
                        ITEM.COMPARE_UNIT,
                        ITEM.COMPARE_LABEL,
                        PRODUCT.ID,
                        PRODUCT.NAME,
                        PRODUCT.AMOUNT,
                        PRODUCT.AMOUNT_UNIT,
                        BOOKMARK_PRODUCT.QUANTITY,
                        DSL.field(
                                DSL.condition(PRODUCT.RETIRED).or(ITEM.RETIRED).or(CATEGORY.RETIRED)),
                        BOOKMARK_PRODUCT.CREATED_AT)
                .from(BOOKMARK_PRODUCT)
                .join(PRODUCT)
                .on(PRODUCT.ID.eq(BOOKMARK_PRODUCT.PRODUCT_ID))
                .join(ITEM)
                .on(ITEM.ID.eq(PRODUCT.ITEM_ID))
                .join(CATEGORY)
                .on(CATEGORY.ID.eq(ITEM.CATEGORY_ID))
                .where(
                        BOOKMARK_PRODUCT.ACCOUNT_ID.eq(accountId),
                        afterCursor(after, BOOKMARK_PRODUCT.CREATED_AT, BookmarkType.PRODUCT, BOOKMARK_PRODUCT.ID));
        return itemBookmarks
                .unionAll(productBookmarks)
                .orderBy(
                        DSL.field(DSL.name(CREATED_AT)).desc(),
                        DSL.field(DSL.name(TYPE)).desc(),
                        DSL.field(DSL.name(BOOKMARK_ID)).desc())
                .limit(limit)
                .fetch(Records.mapping(BookmarkQueryRepository::toDetail));
    }

    private static Condition afterCursor(
            @Nullable BookmarkCursor after, Field<LocalDateTime> createdAt, BookmarkType type, Field<Long> id) {
        if (after == null) {
            return DSL.noCondition();
        }
        return DSL.row(createdAt, DSL.inline(type.name()), id)
                .lt(toStoredTime(after), after.type().name(), after.id());
    }

    // created_at은 Hibernate가 UTC로 적은 DATETIME이다(hibernate.jdbc.time_zone).
    private static LocalDateTime toStoredTime(BookmarkCursor cursor) {
        return LocalDateTime.ofInstant(cursor.createdAt(), ZoneOffset.UTC);
    }

    private static BookmarkDetail toDetail(
            String type,
            Long bookmarkId,
            Long itemId,
            String itemName,
            String itemIconKey,
            String compareUnit,
            String compareLabel,
            Long productId,
            String productName,
            BigDecimal sizeAmount,
            String sizeUnit,
            Integer quantity,
            Boolean retired,
            LocalDateTime createdAt) {
        return new BookmarkDetail(
                BookmarkType.valueOf(type),
                bookmarkId,
                itemId,
                itemName,
                itemIconKey,
                compareUnit,
                compareLabel,
                productId,
                productName,
                sizeAmount,
                sizeUnit,
                quantity,
                retired,
                createdAt.toInstant(ZoneOffset.UTC));
    }
}
