package com.ganeum.pricecheck.service;

import java.math.BigDecimal;
import java.math.RoundingMode;

final class Won {

    private Won() {}

    static long of(BigDecimal price) {
        return price.setScale(0, RoundingMode.HALF_UP).longValueExact();
    }
}
