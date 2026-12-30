package com.ganeum.source.reference;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

public final class ProductTrend {

    private static final int VALUE_SCALE = 2;

    private ProductTrend() {}

    public static List<TrendPoint> average(long itemId, List<ProductUnitPrice> prices) {
        Map<Long, List<ProductUnitPrice>> pricesByProduct =
                prices.stream().collect(Collectors.groupingBy(ProductUnitPrice::productId));
        int mostSurveyedDays =
                pricesByProduct.values().stream().mapToInt(List::size).max().orElse(0);
        Map<LocalDate, List<BigDecimal>> steadyPrices = pricesByProduct.values().stream()
                .filter(productPrices -> productPrices.size() == mostSurveyedDays)
                .flatMap(List::stream)
                .collect(Collectors.groupingBy(
                        ProductUnitPrice::surveyDate,
                        TreeMap::new,
                        Collectors.mapping(ProductUnitPrice::unitPrice, Collectors.toList())));
        return steadyPrices.entrySet().stream()
                .map(entry -> new TrendPoint(
                        itemId,
                        entry.getKey(),
                        PriceSummary.averageOf(entry.getValue()).value().setScale(VALUE_SCALE, RoundingMode.HALF_UP)))
                .toList();
    }

    public record ProductUnitPrice(long productId, LocalDate surveyDate, BigDecimal unitPrice) {}
}
