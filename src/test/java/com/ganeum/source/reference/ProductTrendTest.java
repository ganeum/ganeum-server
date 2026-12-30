package com.ganeum.source.reference;

import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.source.reference.ProductTrend.ProductUnitPrice;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("상품이 여럿인 품목의 추이")
class ProductTrendTest {

    static final long EGG = 50L;
    static final LocalDate FIRST_DAY = LocalDate.of(2026, 11, 16);

    @Test
    @DisplayName("하루라도 덜 조사한 상품은 빼서, 가격이 그대로면 그래프도 그대로다")
    void usesProductsSurveyedMostDays() {
        // given: 등급란은 둘째 날에 조사하지 않았다
        List<ProductUnitPrice> prices = List.of(
                price(1L, 0, "6000"),
                price(1L, 1, "6000"),
                price(1L, 2, "6300"),
                price(2L, 0, "7000"),
                price(2L, 1, "7000"),
                price(2L, 2, "7000"),
                price(3L, 0, "12000"),
                price(3L, 2, "12000"));

        // when
        List<TrendPoint> points = ProductTrend.average(EGG, prices);

        // then
        assertThat(points).containsExactly(point(0, "6500.00"), point(1, "6500.00"), point(2, "6650.00"));
    }

    private static ProductUnitPrice price(long productId, int day, String unitPrice) {
        return new ProductUnitPrice(productId, FIRST_DAY.plusDays(day), new BigDecimal(unitPrice));
    }

    private static TrendPoint point(int day, String value) {
        return new TrendPoint(EGG, FIRST_DAY.plusDays(day), new BigDecimal(value));
    }
}
