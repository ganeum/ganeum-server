package com.ganeum.pricecheck.judgment;

import com.ganeum.pricecheck.judgment.Basis.ItemRange;
import java.math.BigDecimal;
import java.math.MathContext;
import java.math.RoundingMode;

public enum RangePosition {
    LOW,
    MID,
    HIGH;

    private static final BigDecimal THREE = BigDecimal.valueOf(3);

    public static RangePosition of(BigDecimal userUnitPrice, ItemRange range) {
        BigDecimal comparedPrice = userUnitPrice.setScale(range.lowUnitPrice().scale(), RoundingMode.HALF_UP);
        BigDecimal third = range.highUnitPrice().subtract(range.lowUnitPrice()).divide(THREE, MathContext.DECIMAL64);
        if (comparedPrice.compareTo(range.lowUnitPrice().add(third)) < 0) {
            return LOW;
        }
        if (comparedPrice.compareTo(range.highUnitPrice().subtract(third)) > 0) {
            return HIGH;
        }
        return MID;
    }
}
