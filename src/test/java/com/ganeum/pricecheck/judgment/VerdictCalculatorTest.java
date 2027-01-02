package com.ganeum.pricecheck.judgment;

import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.catalog.JudgeBand;
import com.ganeum.pricecheck.judgment.VerdictCalculator.PriceVerdict;
import java.math.BigDecimal;
import java.math.MathContext;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@DisplayName("싸다, 보통, 비싸다 판정")
class VerdictCalculatorTest {

    static final JudgeBand FIVE_PERCENT = new JudgeBand(new BigDecimal("5.0"));

    @ParameterizedTest(name = "기준가 {1}원, 폭 {2}%에서 {0}원은 {3}")
    @CsvSource({
        "9500, 10000, 5.0, CHEAP, -5.0",
        "9501, 10000, 5.0, NORMAL, -4.9",
        "10000, 10000, 5.0, NORMAL, 0.0",
        "10499, 10000, 5.0, NORMAL, 4.9",
        "10500, 10000, 5.0, EXPENSIVE, 5.0",
        "8770, 10000, 12.3, CHEAP, -12.3",
        "11229, 10000, 12.3, NORMAL, 12.2",
        "2104, 2003.81, 5.0, NORMAL, 4.9",
        "20000, 10000, 30.0, EXPENSIVE, 100.0"
    })
    void exactBandIsNotNormal(
            BigDecimal userUnitPrice,
            BigDecimal basisUnitPrice,
            BigDecimal bandPercent,
            Verdict verdict,
            BigDecimal differencePercent) {
        // when
        PriceVerdict result = VerdictCalculator.calculate(userUnitPrice, basisUnitPrice, new JudgeBand(bandPercent));

        // then
        assertThat(result.verdict()).isEqualTo(verdict);
        assertThat(result.differencePercent()).isEqualTo(differencePercent);
    }

    @Test
    @DisplayName("나누어떨어지지 않는 단위가격이어도 3,000원의 95%인 2,850원은 싸다")
    void exactBandSurvivesDivision() {
        // given: 900ml를 100ml 값으로 바꾸면 둘 다 끝없는 소수가 된다
        BigDecimal userUnitPrice = BigDecimal.valueOf(285000).divide(BigDecimal.valueOf(900), MathContext.DECIMAL64);
        BigDecimal basisUnitPrice = BigDecimal.valueOf(300000).divide(BigDecimal.valueOf(900), MathContext.DECIMAL64);

        // when, then
        assertThat(VerdictCalculator.calculate(userUnitPrice, basisUnitPrice, FIVE_PERCENT))
                .isEqualTo(new PriceVerdict(Verdict.CHEAP, new BigDecimal("-5.0")));
    }
}
