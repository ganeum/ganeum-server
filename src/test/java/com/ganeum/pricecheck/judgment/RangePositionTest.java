package com.ganeum.pricecheck.judgment;

import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.catalog.ProductSource;
import com.ganeum.pricecheck.judgment.Basis.ItemRange;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@DisplayName("품목 범위 안의 위치")
class RangePositionTest {

    @ParameterizedTest(name = "{1}원~{2}원에서 {0}원은 {3}")
    @CsvSource({
        "500, 600, 1200, LOW",
        "799, 600, 1200, LOW",
        "800, 600, 1200, MID",
        "1000, 600, 1200, MID",
        "1001, 600, 1200, HIGH",
        "3000, 600, 1200, HIGH",
        "900, 900, 900, MID",
        "899, 900, 900, LOW",
        "901, 900, 900, HIGH",
        "316.666666, 316.67, 316.67, MID",
        "316.66, 316.67, 316.67, LOW"
    })
    void dividesRangeIntoThirds(
            BigDecimal userUnitPrice, BigDecimal lowUnitPrice, BigDecimal highUnitPrice, RangePosition expected) {
        // given
        ItemRange range =
                new ItemRange(ProductSource.CHAMGAGYEOK, lowUnitPrice, highUnitPrice, 22, LocalDate.of(2026, 12, 4));

        // when, then
        assertThat(RangePosition.of(userUnitPrice, range)).isEqualTo(expected);
    }
}
