package com.ganeum.source.reference;

import com.ganeum.global.region.Region;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;

public record ItemPrice(
        long itemId, Region region, LocalDate asOf, BigDecimal unitPrice, SampleKind sampleKind, int sampleCount) {

    private static final int UNIT_PRICE_SCALE = 2;

    public static ItemPrice of(long itemId, LocalDate asOf, RegionAverage average) {
        return new ItemPrice(
                itemId,
                average.region(),
                asOf,
                average.prices().value().setScale(UNIT_PRICE_SCALE, RoundingMode.HALF_UP),
                average.sampleKind(),
                average.prices().count());
    }
}
