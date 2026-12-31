package com.ganeum.source.reference;

import java.math.BigDecimal;

public final class PlausiblePrice {

    private static final BigDecimal LIMIT = BigDecimal.valueOf(3);

    private PlausiblePrice() {}

    public static boolean isPlausible(BigDecimal onlinePrice, BigDecimal storePrice) {
        return onlinePrice.compareTo(storePrice.multiply(LIMIT)) <= 0
                && storePrice.compareTo(onlinePrice.multiply(LIMIT)) <= 0;
    }
}
