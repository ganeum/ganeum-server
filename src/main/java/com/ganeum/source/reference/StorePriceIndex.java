package com.ganeum.source.reference;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

public final class StorePriceIndex {

    // 이보다 적으면 매장 한 곳의 행사가 상품 전체의 변화로 보인다.
    public static final int MIN_STORES = 10;

    private static final int VALUE_SCALE = 2;
    private static final double FIRST_VALUE = 100;

    private StorePriceIndex() {}

    public static List<TrendPoint> calculate(long itemId, List<ProductPriceChange> changes) {
        TreeMap<LocalDate, List<ProductPriceChange>> changesBySurvey = changes.stream()
                .collect(Collectors.groupingBy(ProductPriceChange::to, TreeMap::new, Collectors.toList()));
        TreeMap<LocalDate, Double> valuesBySurvey = new TreeMap<>();
        double value = FIRST_VALUE;
        for (List<ProductPriceChange> surveyChanges : changesBySurvey.values()) {
            valuesBySurvey.putIfAbsent(surveyChanges.getFirst().from(), value);
            value *= Math.exp(averageOf(
                    surveyChanges.stream().map(ProductPriceChange::logRatio).toList()));
            valuesBySurvey.put(surveyChanges.getFirst().to(), value);
        }
        return toMonthlyPoints(itemId, valuesBySurvey);
    }

    private static List<TrendPoint> toMonthlyPoints(long itemId, TreeMap<LocalDate, Double> valuesBySurvey) {
        TreeMap<LocalDate, List<Double>> valuesByMonth = valuesBySurvey.entrySet().stream()
                .collect(Collectors.groupingBy(
                        entry -> entry.getKey().withDayOfMonth(1),
                        TreeMap::new,
                        Collectors.mapping(Map.Entry::getValue, Collectors.toList())));
        if (valuesByMonth.isEmpty()) {
            return List.of();
        }
        double firstMonth = averageOf(valuesByMonth.firstEntry().getValue());
        return valuesByMonth.entrySet().stream()
                .map(entry -> new TrendPoint(
                        itemId,
                        entry.getKey(),
                        BigDecimal.valueOf(averageOf(entry.getValue()) / firstMonth * FIRST_VALUE)
                                .setScale(VALUE_SCALE, RoundingMode.HALF_UP)))
                .toList();
    }

    private static double averageOf(Collection<Double> values) {
        return values.stream().mapToDouble(Double::doubleValue).average().orElseThrow();
    }

    public record ProductPriceChange(long productId, LocalDate from, LocalDate to, double logRatio) {}
}
