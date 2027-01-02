package com.ganeum.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@DisplayName("판정 폭의 경계 가격")
class JudgeBandTest {

    @ParameterizedTest(name = "{0}원에 {1}%면 {2}원 이하는 싸고 {3}원 이상은 비싸다")
    @CsvSource({
        "8700, 5.0, 8265, 9135",
        "3333, 5.0, 3166, 3500",
        "1979.50, 15.0, 1682, 2277",
        "10000, 12.3, 8770, 11230"
    })
    void roundsAwayFromReference(
            BigDecimal referencePrice, BigDecimal percent, long cheapAtMost, long expensiveAtLeast) {
        // given
        JudgeBand band = new JudgeBand(percent);

        // when, then
        assertThat(band.cheapAtMost(referencePrice)).isEqualTo(cheapAtMost);
        assertThat(band.expensiveAtLeast(referencePrice)).isEqualTo(expensiveAtLeast);
    }
}
