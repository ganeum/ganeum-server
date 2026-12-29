package com.ganeum.catalog;

import java.math.BigDecimal;
import lombok.RequiredArgsConstructor;

/** 이름은 product.amount_unit의 CHECK와 같아야 한다. */
@RequiredArgsConstructor
public enum AmountUnit {
    G("g"),
    ML("ml"),
    EA("개"),
    M("m");

    private final String symbol;

    public String label(BigDecimal amount) {
        return amount.stripTrailingZeros().toPlainString() + symbol;
    }
}
