package com.ganeum.source.reference;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import java.math.MathContext;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@DisplayName("매장 가격과 비교한 온라인 이상값")
class PlausiblePriceTest {

    @ParameterizedTest(name = "매장에서 {2}원일 때 온라인 {1}개 {0}원은 {3}")
    @CsvSource({
        "1000, 3, 1000, true",
        "999, 3, 1000, false",
        "3000, 1, 1000, true",
        "3001, 1, 1000, false",
        "7000, 7, 3000, true",
        "0, 1, 1000, false",
        "1000, 1, 0, false"
    })
    void keepsExactLimit(BigDecimal onlinePackPrice, BigDecimal packCount, BigDecimal storePrice, boolean expected) {
        // given
        BigDecimal onePiecePrice = onlinePackPrice.divide(packCount, MathContext.DECIMAL64);

        // when, then
        assertThat(PlausiblePrice.isPlausible(onePiecePrice, storePrice)).isEqualTo(expected);
    }
}
