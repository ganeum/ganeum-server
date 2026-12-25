package com.ganeum.bookmark;

import static com.ganeum.global.jooq.Tables.BOOKMARK_ITEM;
import static com.ganeum.global.jooq.Tables.BOOKMARK_PRODUCT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ganeum.IntegrationTestSupport;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class BookmarkSchemaTest extends IntegrationTestSupport {

    private static final long ACCOUNT_ID = 1L;
    private static final long EGG_ITEM_ID = 50L;
    private static final long SHIN_RAMYUN_PRODUCT_ID = 79L;
    private static final LocalDateTime CREATED_AT = LocalDateTime.of(2026, 12, 13, 0, 0);

    @Test
    void sameItemBookmarkCannotBeSavedTwice() {
        // given
        insertItemBookmark(30, 1);

        // when, then
        assertThatThrownBy(() -> insertItemBookmark(30, 1)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void sameProductBookmarkCannotBeSavedTwice() {
        // given
        insertProductBookmark(1);

        // when, then
        assertThatThrownBy(() -> insertProductBookmark(1)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void otherSizeOrQuantityIsAnotherBookmark() {
        // when
        insertItemBookmark(30, 1);
        insertItemBookmark(10, 1);
        insertItemBookmark(30, 2);
        insertProductBookmark(1);
        insertProductBookmark(2);

        // then
        assertThat(dslContext.fetchCount(BOOKMARK_ITEM)).isEqualTo(3);
        assertThat(dslContext.fetchCount(BOOKMARK_PRODUCT)).isEqualTo(2);
    }

    private void insertItemBookmark(int eggCount, int quantity) {
        dslContext
                .insertInto(BOOKMARK_ITEM)
                .set(BOOKMARK_ITEM.ACCOUNT_ID, ACCOUNT_ID)
                .set(BOOKMARK_ITEM.ITEM_ID, EGG_ITEM_ID)
                .set(BOOKMARK_ITEM.SIZE_AMOUNT, BigDecimal.valueOf(eggCount))
                .set(BOOKMARK_ITEM.SIZE_UNIT, "EA")
                .set(BOOKMARK_ITEM.QUANTITY, quantity)
                .set(BOOKMARK_ITEM.CREATED_AT, CREATED_AT)
                .execute();
    }

    private void insertProductBookmark(int quantity) {
        dslContext
                .insertInto(BOOKMARK_PRODUCT)
                .set(BOOKMARK_PRODUCT.ACCOUNT_ID, ACCOUNT_ID)
                .set(BOOKMARK_PRODUCT.PRODUCT_ID, SHIN_RAMYUN_PRODUCT_ID)
                .set(BOOKMARK_PRODUCT.QUANTITY, quantity)
                .set(BOOKMARK_PRODUCT.CREATED_AT, CREATED_AT)
                .execute();
    }
}
