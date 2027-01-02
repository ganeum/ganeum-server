package com.ganeum.pricecheck.judgment;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

public final class LikelyProducts {

    private static final int COUNT = 3;

    private LikelyProducts() {}

    public static List<PricedProduct> findClosest(List<PricedProduct> products, BigDecimal userUnitPrice) {
        return products.stream()
                .sorted(Comparator.comparing((PricedProduct product) ->
                                product.unitPrice().subtract(userUnitPrice).abs())
                        .thenComparing(PricedProduct::sampleCount, Comparator.reverseOrder())
                        .thenComparing(PricedProduct::id))
                .limit(COUNT)
                .toList();
    }

    public record PricedProduct(long id, String name, BigDecimal unitPrice, int sampleCount) {}
}
