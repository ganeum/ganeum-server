package com.ganeum.source.reference;

import com.ganeum.global.region.Region;
import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

public record RegionAverage(Region region, SampleKind sampleKind, PriceSummary prices) {

    public static List<RegionAverage> of(List<SurveySample> samples) {
        Map<Boolean, List<SurveySample>> samplesByKind = samples.stream()
                .filter(sample -> sample.region().isPresent())
                .collect(Collectors.partitioningBy(SurveySample::isRegionAverage));
        List<SurveySample> marketSamples = samplesByKind.get(false);
        if (!marketSamples.isEmpty()) {
            return averageMarkets(marketSamples);
        }
        return averageRegions(samplesByKind.get(true));
    }

    /** 시장마다 조사한 값이 전국 평균과 벌어진 비율(%). 시장 값이 없는 축산물은 비어 있다. */
    public static List<BigDecimal> findMarketGaps(List<SurveySample> samples) {
        List<SurveySample> marketSamples = withoutLowerGrade(samples.stream()
                .filter(sample -> sample.region().isPresent() && !sample.isRegionAverage())
                .toList());
        if (marketSamples.size() < 2) {
            return List.of();
        }
        PriceSummary national = PriceSummary.averageOf(pricesOf(marketSamples));
        return marketSamples.stream()
                .map(sample -> national.gapPercentOf(sample.price()))
                .toList();
    }

    private static List<RegionAverage> averageMarkets(List<SurveySample> samples) {
        List<RegionAverage> averages = new ArrayList<>();
        averages.add(average(Region.NATIONAL, SampleKind.MARKETS, samples, SurveySample::marketCode));
        groupByRegion(samples)
                .forEach((region, regionSamples) ->
                        averages.add(average(region, SampleKind.MARKETS, regionSamples, SurveySample::marketCode)));
        return averages;
    }

    private static List<RegionAverage> averageRegions(List<SurveySample> samples) {
        Map<Region, List<SurveySample>> samplesByRegion = groupByRegion(samples);
        List<SurveySample> nationalSamples = samplesByRegion.remove(Region.NATIONAL);
        List<SurveySample> sidoSamples =
                samplesByRegion.values().stream().flatMap(List::stream).toList();
        List<RegionAverage> averages = new ArrayList<>();
        samplesByRegion.forEach((region, regionSamples) ->
                averages.add(average(region, SampleKind.REGIONS, regionSamples, SurveySample::kamisRegionCode)));
        nationalAverage(nationalSamples, sidoSamples)
                .ifPresent(prices -> averages.add(new RegionAverage(Region.NATIONAL, SampleKind.REGIONS, prices)));
        return averages;
    }

    private static Optional<PriceSummary> nationalAverage(
            List<SurveySample> nationalSamples, List<SurveySample> sidoSamples) {
        if (nationalSamples == null) {
            return Optional.empty();
        }
        BigDecimal nationalPrice =
                PriceSummary.averageOf(pricesOf(nationalSamples)).value();
        if (sidoSamples.isEmpty()) {
            return Optional.of(new PriceSummary(nationalPrice, nationalPrice, nationalPrice, 1));
        }
        PriceSummary sidoPrices = PriceSummary.averageOf(pricesOf(sidoSamples));
        return Optional.of(new PriceSummary(
                nationalPrice,
                sidoPrices.min(),
                sidoPrices.max(),
                countDistinct(sidoSamples, SurveySample::kamisRegionCode)));
    }

    private static RegionAverage average(
            Region region,
            SampleKind sampleKind,
            List<SurveySample> samples,
            Function<SurveySample, String> sampleKey) {
        List<SurveySample> usedSamples = withoutLowerGrade(samples);
        return new RegionAverage(
                region,
                sampleKind,
                PriceSummary.averageOf(pricesOf(usedSamples)).withCount(countDistinct(usedSamples, sampleKey)));
    }

    private static List<SurveySample> withoutLowerGrade(List<SurveySample> samples) {
        List<SurveySample> usualGradeSamples =
                samples.stream().filter(sample -> !sample.lowerGrade()).toList();
        if (usualGradeSamples.isEmpty()) {
            return samples;
        }
        return usualGradeSamples;
    }

    private static Map<Region, List<SurveySample>> groupByRegion(List<SurveySample> samples) {
        return samples.stream()
                .collect(Collectors.groupingBy(
                        sample -> sample.region().orElseThrow(), TreeMap::new, Collectors.toList()));
    }

    private static List<BigDecimal> pricesOf(List<SurveySample> samples) {
        return samples.stream().map(SurveySample::price).toList();
    }

    private static int countDistinct(List<SurveySample> samples, Function<SurveySample, String> sampleKey) {
        return (int) samples.stream().map(sampleKey).distinct().count();
    }

    public record SurveySample(String kamisRegionCode, String marketCode, BigDecimal price, boolean lowerGrade) {

        Optional<Region> region() {
            return KamisRegion.toRegion(kamisRegionCode);
        }

        boolean isRegionAverage() {
            return marketCode.isEmpty();
        }
    }
}
