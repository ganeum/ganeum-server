package com.ganeum.source.reference;

import com.ganeum.catalog.ProductSource;
import com.ganeum.global.region.Region;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

public record ProductReference(
        long productId,
        ProductSource source,
        Region region,
        LocalDate asOf,
        BasisKind basisKind,
        int price,
        BigDecimal unitPrice,
        int minPrice,
        int maxPrice,
        SampleKind sampleKind,
        int sampleCount,
        boolean fewSamples) {

    public static ProductReference of(
            ReferenceKey key, BasisKind basisKind, SampleKind sampleKind, PriceSummary prices, BigDecimal unitPrice) {
        return new ProductReference(
                key.productId(),
                key.source(),
                key.region(),
                key.asOf(),
                basisKind,
                toWon(prices.value()),
                unitPrice,
                toWon(prices.min()),
                toWon(prices.max()),
                sampleKind,
                prices.count(),
                sampleKind.isFew(prices.count()));
    }

    private static int toWon(BigDecimal price) {
        return price.setScale(0, RoundingMode.HALF_UP).intValueExact();
    }

    public record ReferenceKey(long productId, ProductSource source, Region region, LocalDate asOf) {}
}
