package com.ganeum.source.reference;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class PlausiblePrice {

    private static final BigDecimal LIMIT = BigDecimal.valueOf(3);
    private static final int COMPARE_SCALE = 4;

    private PlausiblePrice() {}

    public static boolean isPlausible(BigDecimal onlinePrice, BigDecimal storePrice) {
        return isWithinLimit(onlinePrice, storePrice) && isWithinLimit(storePrice, onlinePrice);
    }

    private static boolean isWithinLimit(BigDecimal price, BigDecimal otherPrice) {
        return rounded(price).compareTo(rounded(otherPrice.multiply(LIMIT))) <= 0;
    }

    private static BigDecimal rounded(BigDecimal price) {
        return price.setScale(COMPARE_SCALE, RoundingMode.HALF_UP);
    }
}
