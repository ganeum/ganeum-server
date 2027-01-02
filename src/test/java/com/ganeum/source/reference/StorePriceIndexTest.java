package com.ganeum.source.reference;

import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.source.reference.StorePriceIndex.ProductPriceChange;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("매장 가격 변화로 만든 지수")
class StorePriceIndexTest {

    static final long COLA = 1L;
    static final LocalDate SEPTEMBER = LocalDate.of(2026, 9, 11);
    static final LocalDate EARLY_OCTOBER = LocalDate.of(2026, 10, 9);
    static final LocalDate LATE_OCTOBER = LocalDate.of(2026, 10, 23);

    @Test
    @DisplayName("두 상품이 반대로 같은 배율만큼 움직이면 그대로이고, 달마다 조사값의 평균을 낸다")
    void averagesProductsAndMonths() {
        // given
        List<ProductPriceChange> changes = List.of(
                change(11, SEPTEMBER, EARLY_OCTOBER, 2),
                change(12, SEPTEMBER, EARLY_OCTOBER, 0.5),
                change(11, EARLY_OCTOBER, LATE_OCTOBER, 1.2),
                change(12, EARLY_OCTOBER, LATE_OCTOBER, 1.2));

        // when
        List<TrendPoint> points = StorePriceIndex.calculate(COLA, changes);

        // then: 10월은 100과 120의 평균이다
        assertThat(points)
                .extracting(point -> point.date() + " " + point.value())
                .containsExactly("2026-09-01 100.00", "2026-10-01 110.00");
    }

    @Test
    @DisplayName("중간에 들어온 비싼 상품은 들어온 뒤의 변화만 반영한다")
    void newProductDoesNotMoveIndex() {
        // given
        List<ProductPriceChange> changes = List.of(
                change(11, SEPTEMBER, EARLY_OCTOBER, 1),
                change(11, EARLY_OCTOBER, LATE_OCTOBER, 1),
                change(99, EARLY_OCTOBER, LATE_OCTOBER, 1));

        // when
        List<TrendPoint> points = StorePriceIndex.calculate(COLA, changes);

        // then
        assertThat(points).extracting(point -> point.value().intValueExact()).containsExactly(100, 100);
    }

    private static ProductPriceChange change(long productId, LocalDate from, LocalDate to, double ratio) {
        return new ProductPriceChange(productId, from, to, Math.log(ratio));
    }
}
