package com.ganeum.pricecheck.judgment;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.IntPredicate;

public record StorePrices(int cheaper, int same, int pricier, int commonPrice, int commonStores) {

    public static Optional<StorePrices> compare(BigDecimal userUnitPrice, List<PriceGroup> priceGroups) {
        return priceGroups.stream()
                .max(Comparator.comparingInt(PriceGroup::stores)
                        .thenComparing(PriceGroup::price, Comparator.reverseOrder()))
                .map(common -> new StorePrices(
                        countStores(userUnitPrice, priceGroups, comparison -> comparison < 0),
                        countStores(userUnitPrice, priceGroups, comparison -> comparison == 0),
                        countStores(userUnitPrice, priceGroups, comparison -> comparison > 0),
                        common.price(),
                        common.stores()));
    }

    private static int countStores(BigDecimal userUnitPrice, List<PriceGroup> priceGroups, IntPredicate position) {
        return priceGroups.stream()
                .filter(group -> position.test(group.exactUnitPrice().compareTo(userUnitPrice)))
                .mapToInt(PriceGroup::stores)
                .sum();
    }

    public record PriceGroup(int price, BigDecimal exactUnitPrice, int stores) {}
}
