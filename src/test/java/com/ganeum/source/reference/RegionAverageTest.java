package com.ganeum.source.reference;

import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.global.region.Region;
import com.ganeum.source.reference.RegionAverage.SurveySample;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("KAMIS 조사 가격의 지역별 평균")
class RegionAverageTest {

    @Test
    @DisplayName("시장 가격을 평균하고, 광주와 전남은 한 지역으로 합치고, 온라인몰은 뺀다")
    void averagesMarkets() {
        // given
        List<SurveySample> samples = List.of(
                market("1101", "A", 1000),
                market("2401", "B", 2000),
                market("3611", "C", 4000),
                market("9998", "D", 9000));

        // when
        Map<Region, RegionAverage> averages = averageByRegion(samples);

        // then
        assertThat(averages).containsOnlyKeys(Region.NATIONAL, Region.SEOUL, Region.JEONNAM_GWANGJU);
        assertAverage(averages.get(Region.NATIONAL), SampleKind.MARKETS, "2333.333333333333", 1000, 4000, 3);
        assertAverage(averages.get(Region.JEONNAM_GWANGJU), SampleKind.MARKETS, "3000", 2000, 4000, 2);
    }

    @Test
    @DisplayName("한 시장이 두 품종을 조사하면 표본은 하나로 센다")
    void countsMarketsNotRows() {
        // given
        List<SurveySample> samples =
                List.of(market("2601", "A", 1000), market("2601", "A", 2000), market("2601", "B", 3000));

        // when
        RegionAverage ulsan = averageByRegion(samples).get(Region.ULSAN);

        // then
        assertAverage(ulsan, SampleKind.MARKETS, "2000", 1000, 3000, 2);
    }

    @Test
    @DisplayName("중품은 상품 등급을 조사하지 않은 지역에서만 쓴다")
    void usesLowerGradeOnlyWhenAlone() {
        // given
        List<SurveySample> samples =
                List.of(market("1101", "A", 3000), lowerGrade("1101", "A", 2000), lowerGrade("2601", "B", 2500));

        // when
        Map<Region, RegionAverage> averages = averageByRegion(samples);

        // then
        assertAverage(averages.get(Region.NATIONAL), SampleKind.MARKETS, "3000", 3000, 3000, 1);
        assertAverage(averages.get(Region.SEOUL), SampleKind.MARKETS, "3000", 3000, 3000, 1);
        assertAverage(averages.get(Region.ULSAN), SampleKind.MARKETS, "2500", 2500, 2500, 1);
    }

    @Test
    @DisplayName("시장 가격이 없는 축산물은 KAMIS가 낸 전국 평균을 쓰고, 조사한 지역 수를 표본으로 센다")
    void usesPublishedAverageForLivestock() {
        // given
        List<SurveySample> samples =
                List.of(region("1000", 2550), region("1101", 2800), region("2401", 2400), region("3611", 2300));

        // when
        Map<Region, RegionAverage> averages = averageByRegion(samples);

        // then
        assertAverage(averages.get(Region.NATIONAL), SampleKind.REGIONS, "2550", 2300, 2800, 3);
        assertAverage(averages.get(Region.SEOUL), SampleKind.REGIONS, "2800", 2800, 2800, 1);
        assertAverage(averages.get(Region.JEONNAM_GWANGJU), SampleKind.REGIONS, "2350", 2300, 2400, 2);
    }

    @Test
    @DisplayName("시장 값이 전국 평균과 벌어진 비율에는 중품, 지역 평균, 한 시장만 조사한 값을 넣지 않는다")
    void findsMarketGaps() {
        // given
        List<SurveySample> marketSamples = List.of(
                market("1101", "A", 800),
                market("2601", "B", 1000),
                market("3911", "C", 1200),
                lowerGrade("1101", "A", 100));

        // when, then
        assertThat(RegionAverage.findMarketGaps(marketSamples))
                .usingComparatorForType(BigDecimal::compareTo, BigDecimal.class)
                .containsExactly(BigDecimal.valueOf(20), BigDecimal.ZERO, BigDecimal.valueOf(20));
        assertThat(RegionAverage.findMarketGaps(List.of(region("1000", 2550), region("1101", 2800))))
                .isEmpty();
        assertThat(RegionAverage.findMarketGaps(List.of(market("1101", "A", 800), market("1101", "A", 1600))))
                .isEmpty();
    }

    private static void assertAverage(
            RegionAverage average, SampleKind sampleKind, String value, int min, int max, int count) {
        assertThat(average.sampleKind()).isEqualTo(sampleKind);
        assertThat(average.prices().value()).isEqualByComparingTo(value);
        assertThat(average.prices().min()).isEqualByComparingTo(BigDecimal.valueOf(min));
        assertThat(average.prices().max()).isEqualByComparingTo(BigDecimal.valueOf(max));
        assertThat(average.prices().count()).isEqualTo(count);
    }

    private static Map<Region, RegionAverage> averageByRegion(List<SurveySample> samples) {
        return RegionAverage.of(samples).stream().collect(Collectors.toMap(RegionAverage::region, Function.identity()));
    }

    private static SurveySample market(String kamisRegionCode, String marketCode, int price) {
        return new SurveySample(kamisRegionCode, marketCode, BigDecimal.valueOf(price), false);
    }

    private static SurveySample lowerGrade(String kamisRegionCode, String marketCode, int price) {
        return new SurveySample(kamisRegionCode, marketCode, BigDecimal.valueOf(price), true);
    }

    private static SurveySample region(String kamisRegionCode, int price) {
        return market(kamisRegionCode, "", price);
    }
}
