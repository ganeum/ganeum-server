package com.ganeum.source.reference;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.List;

public record PriceSummary(BigDecimal value, BigDecimal min, BigDecimal max, int count) {

    public static PriceSummary medianOf(List<BigDecimal> prices) {
        List<BigDecimal> sorted = prices.stream().sorted().toList();
        int middle = sorted.size() / 2;
        BigDecimal median = sorted.get(middle);
        if (sorted.size() % 2 == 0) {
            median = averageOf(sorted.subList(middle - 1, middle + 1)).value();
        }
        return new PriceSummary(median, sorted.getFirst(), sorted.getLast(), sorted.size());
    }

    public PriceSummary multiply(int times) {
        BigDecimal multiplier = BigDecimal.valueOf(times);
        return new PriceSummary(value.multiply(multiplier), min.multiply(multiplier), max.multiply(multiplier), count);
    }

    public BigDecimal gapPercentOf(BigDecimal price) {
        return price.subtract(value).abs().multiply(BigDecimal.valueOf(100)).divide(value, MathContext.DECIMAL64);
    }

    public PriceSummary withCount(int sampleCount) {
        return new PriceSummary(value, min, max, sampleCount);
    }

    public static PriceSummary averageOf(List<BigDecimal> prices) {
        List<BigDecimal> sorted = prices.stream().sorted().toList();
        BigDecimal sum = sorted.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        return new PriceSummary(
                sum.divide(BigDecimal.valueOf(sorted.size()), MathContext.DECIMAL64),
                sorted.getFirst(),
                sorted.getLast(),
                sorted.size());
    }
}
