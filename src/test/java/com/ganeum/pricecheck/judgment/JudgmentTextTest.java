package com.ganeum.pricecheck.judgment;

import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.catalog.ProductSource;
import com.ganeum.pricecheck.judgment.Basis.ItemRange;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@DisplayName("판정 문장")
class JudgmentTextTest {

    static final BigDecimal UNIT_PRICE = BigDecimal.valueOf(900);

    @ParameterizedTest
    @CsvSource({
        "22, LOW, 12월 4일에 조사한 라면 상품 22개 중에서 싼 쪽이에요.",
        "22, MID, 12월 4일에 조사한 라면 상품 22개 중에서 가운데쯤이에요.",
        "22, HIGH, 12월 4일에 조사한 라면 상품 22개 중에서 비싼 쪽이에요.",
        "1, LOW, 12월 4일에 조사한 라면 상품 하나보다 싸요.",
        "1, MID, 12월 4일에 조사한 라면 상품 하나와 값이 같아요.",
        "1, HIGH, 12월 4일에 조사한 라면 상품 하나보다 비싸요."
    })
    @DisplayName("참고 판정은 「비싼 편」이라고 단정하지 않고, 상품이 하나뿐이면 그 상품과 비교한다")
    void referenceSentence(int productCount, RangePosition position, String expected) {
        // given
        ItemRange range = new ItemRange(
                ProductSource.CHAMGAGYEOK, UNIT_PRICE, UNIT_PRICE, productCount, LocalDate.of(2026, 12, 4));

        // when, then
        assertThat(JudgmentText.referenceSentence("라면", range, position)).isEqualTo(expected);
    }
}
