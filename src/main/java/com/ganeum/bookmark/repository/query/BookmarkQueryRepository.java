package com.ganeum.bookmark.repository.query;

import static com.ganeum.global.jooq.Tables.BOOKMARK_ITEM;
import static com.ganeum.global.jooq.Tables.BOOKMARK_PRODUCT;
import static com.ganeum.global.jooq.Tables.CATEGORY;
import static com.ganeum.global.jooq.Tables.ITEM;
import static com.ganeum.global.jooq.Tables.PRODUCT;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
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
public class BookmarkQueryRepository {

    private final DSLContext dslContext;

    public List<BookmarkItemDetail> findItems(long accountId, long beforeId, int limit) {
        return dslContext
                .select(
                        BOOKMARK_ITEM.ID,
                        ITEM.ID,
                        ITEM.DISPLAY_NAME,
                        ITEM.ICON_KEY,
                        ITEM.COMPARE_UNIT,
                        ITEM.COMPARE_LABEL,
                        BOOKMARK_ITEM.SIZE_AMOUNT,
                        BOOKMARK_ITEM.SIZE_UNIT,
                        BOOKMARK_ITEM.QUANTITY,
                        DSL.field(DSL.condition(ITEM.RETIRED).or(CATEGORY.RETIRED)),
                        toInstant(BOOKMARK_ITEM.CREATED_AT))
                .from(BOOKMARK_ITEM)
                .join(ITEM)
                .on(ITEM.ID.eq(BOOKMARK_ITEM.ITEM_ID))
                .join(CATEGORY)
                .on(CATEGORY.ID.eq(ITEM.CATEGORY_ID))
                .where(BOOKMARK_ITEM.ACCOUNT_ID.eq(accountId), olderThan(BOOKMARK_ITEM.ID, beforeId))
                .orderBy(BOOKMARK_ITEM.ID.desc())
                .limit(limit)
                .fetch(Records.mapping(BookmarkItemDetail::new));
    }

    public List<BookmarkProductDetail> findProducts(long accountId, long beforeId, int limit) {
        return dslContext
                .select(
                        BOOKMARK_PRODUCT.ID,
                        PRODUCT.ID,
                        PRODUCT.NAME,
                        PRODUCT.AMOUNT,
                        PRODUCT.AMOUNT_UNIT,
                        ITEM.ID,
                        ITEM.DISPLAY_NAME,
                        ITEM.ICON_KEY,
                        BOOKMARK_PRODUCT.QUANTITY,
                        DSL.field(
                                DSL.condition(PRODUCT.RETIRED).or(ITEM.RETIRED).or(CATEGORY.RETIRED)),
                        toInstant(BOOKMARK_PRODUCT.CREATED_AT))
                .from(BOOKMARK_PRODUCT)
                .join(PRODUCT)
                .on(PRODUCT.ID.eq(BOOKMARK_PRODUCT.PRODUCT_ID))
                .join(ITEM)
                .on(ITEM.ID.eq(PRODUCT.ITEM_ID))
                .join(CATEGORY)
                .on(CATEGORY.ID.eq(ITEM.CATEGORY_ID))
                .where(BOOKMARK_PRODUCT.ACCOUNT_ID.eq(accountId), olderThan(BOOKMARK_PRODUCT.ID, beforeId))
                .orderBy(BOOKMARK_PRODUCT.ID.desc())
                .limit(limit)
                .fetch(Records.mapping(BookmarkProductDetail::new));
    }

    // cursor가 없으면 IdCursor는 0을 준다. 최신부터 읽으므로 0은 조건 없음이다.
    private static Condition olderThan(Field<Long> bookmarkId, long beforeId) {
        if (beforeId == 0) {
            return DSL.noCondition();
        }
        return bookmarkId.lt(beforeId);
    }

    // created_at은 Hibernate가 UTC로 적은 DATETIME이다(hibernate.jdbc.time_zone).
    private static Field<Instant> toInstant(Field<LocalDateTime> createdAt) {
        return createdAt.convertFrom(storedTime -> storedTime.toInstant(ZoneOffset.UTC));
    }
}
