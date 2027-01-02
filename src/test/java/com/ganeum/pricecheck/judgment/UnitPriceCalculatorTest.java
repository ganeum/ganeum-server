package com.ganeum.pricecheck.judgment;

import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.catalog.PackSize;
import com.ganeum.catalog.ProductSource;
import com.ganeum.catalog.Quantity;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Optional;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@DisplayName("입력한 가격을 비교 단위 가격으로 바꾸기")
class UnitPriceCalculatorTest {

    static final Quantity ONE_PIECE = Quantity.of(BigDecimal.ONE, "EA");
    static final Quantity HUNDRED_ML = Quantity.of(BigDecimal.valueOf(100), "ML");
    static final Quantity HUNDRED_GRAMS = Quantity.of(BigDecimal.valueOf(100), "G");

    @ParameterizedTest(name = "{0}{1} {2}개에 {3}원이면 {4}{5}에 {6}원이다")
    @CsvSource({
        "900, ML, 1, 2980, 100, ML, 331.11",
        "0.9, L, 2, 5400, 100, ML, 300.00",
        "600, G, 1, 13900, 100, G, 2316.67",
        "10, KG, 1, 35000, 1, KG, 3500.00",
        "15, EA, 2, 9000, 30, EA, 9000.00",
        "3, EA, 1, 5940, 1, EA, 1980.00"
    })
    void convertsInputWithoutProduct(
            BigDecimal amount,
            String unit,
            int quantity,
            BigDecimal price,
            BigDecimal compareAmount,
            String compareUnit,
            BigDecimal expected) {
        // given
        Purchase purchase = new Purchase(price, Quantity.of(amount, unit), quantity);

        // when
        Optional<BigDecimal> unitPrice = UnitPriceCalculator.calculate(
                purchase, Optional.empty(), Quantity.of(compareAmount, compareUnit), ProductSource.KAMIS);

        // then
        assertThat(rounded(unitPrice)).contains(expected);
    }

    @Test
    @DisplayName("무게로 산 사과를 개수 값으로 바꾸지 않는다")
    void doesNotGuessPiecesFromWeight() {
        // given
        Purchase oneKilogram = purchase("1", "KG", 1, 9900);

        // when, then
        assertThat(UnitPriceCalculator.calculate(oneKilogram, Optional.empty(), ONE_PIECE, ProductSource.KAMIS))
                .isEmpty();
    }

    @Test
    @DisplayName("길이로 입력한 라면을 한 개로 세지 않는다")
    void doesNotCountLengthAsPiece() {
        // given
        Purchase oneMeter = purchase("1", "M", 1, 900);

        // when, then
        assertThat(UnitPriceCalculator.calculate(oneMeter, Optional.empty(), ONE_PIECE, ProductSource.CHAMGAGYEOK))
                .isEmpty();
    }

    @Test
    @DisplayName("120g짜리 라면 5개는 라면 한 개 값으로 바꾼다")
    void countsPackagedPieces() {
        // given
        Purchase fiveRamen = purchase("120", "G", 5, 4500);

        // when, then
        assertThat(UnitPriceCalculator.calculate(fiveRamen, Optional.empty(), ONE_PIECE, ProductSource.CHAMGAGYEOK))
                .contains(BigDecimal.valueOf(900));
    }

    @Test
    @DisplayName("상품을 골랐으면 개수로 적어도, 다른 용량으로 적어도 그 상품의 용량으로 계산한다")
    void usesSizeOfChosenProduct() {
        // given
        Optional<PackSize> milk = PackSize.of(BigDecimal.valueOf(900), "ML", 1, ProductSource.CHAMGAGYEOK);
        Optional<PackSize> sixCupRamen = PackSize.of(BigDecimal.valueOf(684), "G", 6, ProductSource.CHAMGAGYEOK);

        // when, then
        assertThat(rounded(calculate(purchase("2", "EA", 1, 5400), milk, HUNDRED_ML)))
                .contains(new BigDecimal("300.00"));
        assertThat(rounded(calculate(purchase("1.8", "L", 1, 5400), milk, HUNDRED_ML)))
                .contains(new BigDecimal("300.00"));
        assertThat(rounded(calculate(purchase("6", "EA", 1, 6600), sixCupRamen, ONE_PIECE)))
                .contains(new BigDecimal("1100.00"));
        assertThat(rounded(calculate(purchase("684", "G", 1, 6600), sixCupRamen, ONE_PIECE)))
                .contains(new BigDecimal("1100.00"));
        assertThat(rounded(calculate(purchase("114", "G", 6, 6840), sixCupRamen, HUNDRED_GRAMS)))
                .contains(new BigDecimal("1000.00"));
    }

    @Test
    @DisplayName("참가격에 5개로만 적힌 라면도 무게로 입력하면 한 개 값으로 바꾼다")
    void fallsBackToInputSize() {
        // given
        Optional<PackSize> fivePackRamen = PackSize.of(BigDecimal.valueOf(5), "EA", 5, ProductSource.CHAMGAGYEOK);

        // when, then
        assertThat(rounded(calculate(purchase("120", "G", 5, 4500), fivePackRamen, ONE_PIECE)))
                .contains(new BigDecimal("900.00"));
    }

    private static Optional<BigDecimal> calculate(Purchase purchase, Optional<PackSize> product, Quantity basis) {
        return UnitPriceCalculator.calculate(purchase, product, basis, ProductSource.CHAMGAGYEOK);
    }

    private static Purchase purchase(String amount, String unit, int quantity, int price) {
        return new Purchase(BigDecimal.valueOf(price), Quantity.of(new BigDecimal(amount), unit), quantity);
    }

    private static Optional<BigDecimal> rounded(Optional<BigDecimal> unitPrice) {
        return unitPrice.map(price -> price.setScale(2, RoundingMode.HALF_UP));
    }
}
