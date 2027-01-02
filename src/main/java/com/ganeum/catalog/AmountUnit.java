package com.ganeum.catalog;

import java.math.BigDecimal;
import lombok.RequiredArgsConstructor;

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
