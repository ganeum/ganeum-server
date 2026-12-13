package com.ganeum.records;

import static com.ganeum.global.jooq.Tables.FAVORITE_ITEM;
import static com.ganeum.global.jooq.Tables.FAVORITE_PRODUCT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ganeum.IntegrationTestSupport;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class FavoriteSchemaTest extends IntegrationTestSupport {

    private static final long ACCOUNT_ID = 1L;
    private static final long EGG_ITEM_ID = 50L;
    private static final long SHIN_RAMYUN_PRODUCT_ID = 79L;
    private static final LocalDateTime CREATED_AT = LocalDateTime.of(2026, 12, 13, 0, 0);

    @Test
    void sameItemFavoriteCannotBeSavedTwice() {
        insertItemFavorite(30, 1);

        assertThatThrownBy(() -> insertItemFavorite(30, 1)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void sameProductFavoriteCannotBeSavedTwice() {
        insertProductFavorite(1);

        assertThatThrownBy(() -> insertProductFavorite(1)).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    void otherSizeOrQuantityIsAnotherFavorite() {
        insertItemFavorite(30, 1);
        insertItemFavorite(10, 1);
        insertItemFavorite(30, 2);
        insertProductFavorite(1);
        insertProductFavorite(2);

        assertThat(dslContext.fetchCount(FAVORITE_ITEM)).isEqualTo(3);
        assertThat(dslContext.fetchCount(FAVORITE_PRODUCT)).isEqualTo(2);
    }

    private void insertItemFavorite(int eggCount, int quantity) {
        dslContext
                .insertInto(FAVORITE_ITEM)
                .set(FAVORITE_ITEM.ACCOUNT_ID, ACCOUNT_ID)
                .set(FAVORITE_ITEM.ITEM_ID, EGG_ITEM_ID)
                .set(FAVORITE_ITEM.SIZE_AMOUNT, BigDecimal.valueOf(eggCount))
                .set(FAVORITE_ITEM.SIZE_UNIT, "EA")
                .set(FAVORITE_ITEM.QUANTITY, quantity)
                .set(FAVORITE_ITEM.CREATED_AT, CREATED_AT)
                .execute();
    }

    private void insertProductFavorite(int quantity) {
        dslContext
                .insertInto(FAVORITE_PRODUCT)
                .set(FAVORITE_PRODUCT.ACCOUNT_ID, ACCOUNT_ID)
                .set(FAVORITE_PRODUCT.PRODUCT_ID, SHIN_RAMYUN_PRODUCT_ID)
                .set(FAVORITE_PRODUCT.QUANTITY, quantity)
                .set(FAVORITE_PRODUCT.CREATED_AT, CREATED_AT)
                .execute();
    }
}
