package com.ganeum.catalog;

import java.math.BigDecimal;
import java.math.RoundingMode;

public record JudgeBand(BigDecimal percent) {

    private static final BigDecimal HUNDRED = BigDecimal.valueOf(100);

    public long cheapAtMost(BigDecimal referencePrice) {
        return priceAt(referencePrice, HUNDRED.subtract(percent), RoundingMode.FLOOR);
    }

    public long expensiveAtLeast(BigDecimal referencePrice) {
        return priceAt(referencePrice, HUNDRED.add(percent), RoundingMode.CEILING);
    }

    private static long priceAt(BigDecimal referencePrice, BigDecimal percentOfReference, RoundingMode roundingMode) {
        return referencePrice
                .multiply(percentOfReference)
                .divide(HUNDRED, 0, roundingMode)
                .longValueExact();
    }
}
