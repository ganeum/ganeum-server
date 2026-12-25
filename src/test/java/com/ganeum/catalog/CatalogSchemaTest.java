package com.ganeum.catalog;

import static com.ganeum.global.jooq.Tables.PRODUCT;
import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.IntegrationTestSupport;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;

class CatalogSchemaTest extends IntegrationTestSupport {

    private static final LocalDateTime CREATED_AT = LocalDateTime.of(2026, 12, 1, 0, 0);

    @Test
    void catalogProductKeepsItsNumberAndOnlineProductStartsAtOneMillion() {
        // given: 번호를 직접 정한 카탈로그 상품이 있다
        dslContext
                .insertInto(PRODUCT)
                .set(PRODUCT.ID, 1395L)
                .set(PRODUCT.ITEM_ID, 94L)
                .set(PRODUCT.ORIGIN, "CATALOG")
                .set(PRODUCT.SOURCE_KEY, "참가격:1395")
                .set(PRODUCT.NAME, "콩나물(380g)")
                .set(PRODUCT.CLEAN_NAME, "콩나물")
                .set(PRODUCT.SPEC_LABEL, "380g")
                .set(PRODUCT.CREATED_AT, CREATED_AT)
                .execute();

        // when: 번호 없이 온라인 상품을 저장한다
        dslContext
                .insertInto(PRODUCT)
                .set(PRODUCT.ITEM_ID, 94L)
                .set(PRODUCT.ORIGIN, "ONLINE")
                .set(PRODUCT.NAME, "콩나물 300g")
                .set(PRODUCT.CLEAN_NAME, "콩나물")
                .set(PRODUCT.SPEC_LABEL, "300g")
                .set(PRODUCT.CREATED_AT, CREATED_AT)
                .execute();

        // then
        Long onlineId = dslContext
                .select(PRODUCT.ID)
                .from(PRODUCT)
                .where(PRODUCT.ORIGIN.eq("ONLINE"))
                .fetchSingle(PRODUCT.ID);
        assertThat(onlineId).isGreaterThanOrEqualTo(1_000_000L);
    }
}
