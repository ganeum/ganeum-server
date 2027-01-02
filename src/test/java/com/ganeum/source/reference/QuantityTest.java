package com.ganeum.source.reference;

import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.catalog.AmountUnit;
import com.ganeum.catalog.PackSize;
import com.ganeum.catalog.Quantity;
import java.math.BigDecimal;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@DisplayName("비교 단위로 환산하기")
class QuantityTest {

    @ParameterizedTest(name = "{0}{1}에 {2}원이면 {3}{4}에 {5}원이다")
    @CsvSource({
        "10, 개, 18400, 3, EA, 5520.00",
        "30, 구, 7000, 30, EA, 7000.00",
        "1, 손, 5000, 1, EA, 2500.00",
        "20, kg, 60000, 1, KG, 3000.00",
        "500, g, 4990, 1, KG, 9980.00",
        "1, L, 2900, 100, ML, 290.00"
    })
    void convertsSurveyUnitToCompareUnit(
            BigDecimal unitSize,
            String unitName,
            BigDecimal price,
            BigDecimal compareAmount,
            String compareUnit,
            BigDecimal expectedUnitPrice) {
        // given
        Quantity surveyed = SurveyQuantity.of(unitSize, unitName).orElseThrow();
        Quantity compareBasis = Quantity.of(compareAmount, compareUnit);

        // when, then
        assertThat(surveyed.unitPrice(price, compareBasis)).contains(expectedUnitPrice);
    }

    @Test
    @DisplayName("무게로 조사한 값은 한 마리 값으로 바꾸지 않고, 모르는 단위는 읽지 않는다")
    void doesNotGuess() {
        // given
        Quantity oneKilogram = SurveyQuantity.of(BigDecimal.ONE, "kg").orElseThrow();
        Quantity onePiece = Quantity.of(BigDecimal.ONE, "EA");

        // when, then
        assertThat(oneKilogram.unitPrice(BigDecimal.valueOf(9000), onePiece)).isEmpty();
        assertThat(SurveyQuantity.of(BigDecimal.ONE, "상자")).isEmpty();
    }

    @Test
    @DisplayName("용량이 g인 컵라면도 한 개 값으로 비교하고, 바디워시는 g과 ml을 같은 양으로 본다")
    void comparesPackedProducts() {
        // given
        PackSize sixCupRamen = new PackSize(grams("684"), 6, true);
        PackSize bodyWash = new PackSize(grams("900"), 1, true);

        // when, then
        assertThat(sixCupRamen.unitPrice(BigDecimal.valueOf(6600), Quantity.of(BigDecimal.ONE, "EA")))
                .contains(new BigDecimal("1100.00"));
        assertThat(bodyWash.unitPrice(BigDecimal.valueOf(9000), Quantity.of(BigDecimal.valueOf(100), "ML")))
                .contains(new BigDecimal("1000.00"));
    }

    @Test
    @DisplayName("3kg짜리 커피믹스나 무게로 파는 과일은 한 개로 세지 않는다")
    void doesNotCountWeightAsPieces() {
        // given
        PackSize bulkCoffeeMix = new PackSize(grams("3000"), 1, true);
        PackSize freshFruit = new PackSize(grams("400"), 1, false);
        Quantity onePiece = Quantity.of(BigDecimal.ONE, "EA");

        // when, then
        assertThat(bulkCoffeeMix.unitPrice(BigDecimal.valueOf(36000), onePiece)).isEmpty();
        assertThat(freshFruit.unitPrice(BigDecimal.valueOf(9000), onePiece)).isEmpty();
    }

    private static Quantity grams(String amount) {
        return new Quantity(new BigDecimal(amount), AmountUnit.G);
    }
}
