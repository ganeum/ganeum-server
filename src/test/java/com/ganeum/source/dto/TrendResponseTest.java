package com.ganeum.source.dto;

import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.source.dto.TrendResponse.Point;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@DisplayName("추이의 변동률")
class TrendResponseTest {

    @ParameterizedTest(name = "{0}에서 {1}로 바뀌면 {2}%다")
    @CsvSource({"2001, 2002, 0.0", "2000, 2001, 0.1", "4000, 3000, -25.0", "100, 100, 0.0"})
    void roundsChangeOnce(BigDecimal first, BigDecimal last, BigDecimal expected) {
        // given
        List<Point> points =
                List.of(new Point(LocalDate.of(2026, 1, 1), first), new Point(LocalDate.of(2026, 12, 1), last));

        // when, then
        assertThat(TrendResponse.ofIndex("라면", "KOSIS", points).changePct()).isEqualTo(expected);
    }
}
