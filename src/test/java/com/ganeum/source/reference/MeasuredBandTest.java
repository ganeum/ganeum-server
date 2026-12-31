package com.ganeum.source.reference;

import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.source.reference.MeasuredBand.BandRule;
import com.ganeum.source.reference.MeasuredBand.PriceGap;
import java.math.BigDecimal;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@DisplayName("품목별 판정 폭")
class MeasuredBandTest {

    static final long PORK = 51L;
    static final BandRule FIVE_SAMPLES = new BandRule(28, 5);

    @Test
    @DisplayName("벌어진 비율의 중앙값을 소수 첫째 자리까지 폭으로 쓴다")
    void usesMedianGap() {
        // given
        List<PriceGap> gaps = gaps(PORK, "0", "3.2", "12.345", "18", "90");

        // when
        List<MeasuredBand> bands = MeasuredBand.measure(gaps, FIVE_SAMPLES);

        // then
        assertThat(bands).containsExactly(new MeasuredBand(PORK, new BigDecimal("12.3"), 5));
    }

    @Test
    @DisplayName("폭은 5%보다 좁거나 30%보다 넓어지지 않는다")
    void staysBetweenLimits() {
        // when, then
        assertThat(MeasuredBand.measure(gaps(PORK, "0", "0", "1", "2", "40"), FIVE_SAMPLES))
                .extracting(MeasuredBand::percent)
                .containsExactly(new BigDecimal("5.0"));
        assertThat(MeasuredBand.measure(gaps(PORK, "10", "40", "41", "42", "43"), FIVE_SAMPLES))
                .extracting(MeasuredBand::percent)
                .containsExactly(new BigDecimal("30.0"));
    }

    @Test
    @DisplayName("가격이 모자란 품목은 폭을 구하지 않는다")
    void needsEnoughSamples() {
        // when, then
        assertThat(MeasuredBand.measure(gaps(PORK, "10", "11", "12", "13"), FIVE_SAMPLES))
                .isEmpty();
    }

    @ParameterizedTest
    @CsvSource({"900, true", "300, true", "2700, true", "299, false", "2701, false"})
    @DisplayName("한 개에 900원인 상품의 온라인 가격은 300원부터 2,700원까지만 믿는다")
    void dropsOnlinePriceFarFromStorePrice(BigDecimal onlinePrice, boolean plausible) {
        // when, then
        assertThat(PlausiblePrice.isPlausible(onlinePrice, BigDecimal.valueOf(900)))
                .isEqualTo(plausible);
    }

    private static List<PriceGap> gaps(long itemId, String... percents) {
        return Arrays.stream(percents)
                .map(percent -> new PriceGap(itemId, new BigDecimal(percent)))
                .toList();
    }
}
