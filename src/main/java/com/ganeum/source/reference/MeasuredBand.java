package com.ganeum.source.reference;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.stream.Collectors;

public record MeasuredBand(long itemId, BigDecimal percent, int sampleCount) {

    private static final BigDecimal NARROWEST = new BigDecimal("5.0");
    private static final BigDecimal WIDEST = new BigDecimal("30.0");

    public static List<MeasuredBand> measure(List<PriceGap> gaps, BandRule rule) {
        return gaps.stream()
                .collect(Collectors.groupingBy(
                        PriceGap::itemId, Collectors.mapping(PriceGap::percent, Collectors.toList())))
                .entrySet()
                .stream()
                .filter(entry -> entry.getValue().size() >= rule.enoughSamples())
                .map(entry -> new MeasuredBand(
                        entry.getKey(),
                        clamp(PriceSummary.medianOf(entry.getValue()).value()),
                        entry.getValue().size()))
                .toList();
    }

    private static BigDecimal clamp(BigDecimal percent) {
        return percent.setScale(1, RoundingMode.HALF_UP).max(NARROWEST).min(WIDEST);
    }

    public record PriceGap(long itemId, BigDecimal percent) {}

    public record BandRule(int days, int enoughSamples) {}
}
