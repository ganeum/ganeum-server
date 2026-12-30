package com.ganeum.source;

import static com.ganeum.global.jooq.Tables.ITEM_REFERENCE;
import static com.ganeum.global.jooq.Tables.PRODUCT_REFERENCE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ganeum.IntegrationTestSupport;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

@DisplayName("계산값 테이블의 제약")
class ReferenceSchemaTest extends IntegrationTestSupport {

    static final LocalDate AS_OF = LocalDate.of(2026, 12, 4);
    static final LocalDateTime COMPUTED_AT = LocalDateTime.of(2026, 12, 30, 6, 0);

    @Test
    @DisplayName("상품, 출처, 지역, 조사일이 같은 기준가는 하나만 저장할 수 있다")
    void oneReferencePerProductSourceRegionAndDate() {
        // given
        insertProductReference("NATIONAL", AS_OF);
        insertProductReference("11", AS_OF);
        insertProductReference("NATIONAL", AS_OF.plusDays(14));

        // when, then
        assertThatThrownBy(() -> insertProductReference("NATIONAL", AS_OF))
                .isInstanceOf(DataIntegrityViolationException.class);
        assertThat(dslContext.fetchCount(PRODUCT_REFERENCE)).isEqualTo(3);
    }

    @Test
    @DisplayName("품목 기준가에는 가격이, 품목 범위에는 최저와 최고가 있어야 한다")
    void itemReferenceNeedsValuesOfItsKind() {
        // given
        BigDecimal unitPrice = new BigDecimal("3816.00");

        // when
        insertItemReference("PRICE", 3816, unitPrice, null, null);
        insertItemReference("RANGE", null, null, unitPrice, unitPrice);

        // then
        assertThat(dslContext.fetchCount(ITEM_REFERENCE)).isEqualTo(2);
        assertThatThrownBy(() -> insertItemReference("PRICE", null, null, unitPrice, unitPrice))
                .hasMessageContaining("ck_item_reference_4");
        assertThatThrownBy(() -> insertItemReference("RANGE", 3816, unitPrice, unitPrice, null))
                .hasMessageContaining("ck_item_reference_4");
    }

    private void insertProductReference(String regionCode, LocalDate asOf) {
        dslContext
                .insertInto(PRODUCT_REFERENCE)
                .set(PRODUCT_REFERENCE.PRODUCT_ID, 79L)
                .set(PRODUCT_REFERENCE.SOURCE, "CHAMGAGYEOK")
                .set(PRODUCT_REFERENCE.REGION_CODE, regionCode)
                .set(PRODUCT_REFERENCE.AS_OF, asOf)
                .set(PRODUCT_REFERENCE.BASIS_KIND, "MEDIAN")
                .set(PRODUCT_REFERENCE.PRICE, 3950)
                .set(PRODUCT_REFERENCE.MIN_PRICE, 3480)
                .set(PRODUCT_REFERENCE.MAX_PRICE, 4900)
                .set(PRODUCT_REFERENCE.SAMPLE_KIND, "STORES")
                .set(PRODUCT_REFERENCE.SAMPLE_COUNT, 412)
                .set(PRODUCT_REFERENCE.FEW_SAMPLES, false)
                .set(PRODUCT_REFERENCE.COMPUTED_AT, COMPUTED_AT)
                .execute();
    }

    private void insertItemReference(
            String kind, Integer price, BigDecimal unitPrice, BigDecimal lowUnitPrice, BigDecimal highUnitPrice) {
        dslContext
                .insertInto(ITEM_REFERENCE)
                .set(ITEM_REFERENCE.ITEM_ID, 10L)
                .set(ITEM_REFERENCE.KIND, kind)
                .set(ITEM_REFERENCE.SOURCE, "KAMIS")
                .set(ITEM_REFERENCE.REGION_CODE, "NATIONAL")
                .set(ITEM_REFERENCE.AS_OF, AS_OF)
                .set(ITEM_REFERENCE.PRICE, price)
                .set(ITEM_REFERENCE.UNIT_PRICE, unitPrice)
                .set(ITEM_REFERENCE.LOW_UNIT_PRICE, lowUnitPrice)
                .set(ITEM_REFERENCE.HIGH_UNIT_PRICE, highUnitPrice)
                .set(ITEM_REFERENCE.SAMPLE_KIND, "MARKETS")
                .set(ITEM_REFERENCE.SAMPLE_COUNT, 48)
                .set(ITEM_REFERENCE.COMPUTED_AT, COMPUTED_AT)
                .execute();
    }
}
