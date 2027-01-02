package com.ganeum.pricecheck.judgment;

import com.ganeum.catalog.Quantity;
import java.math.BigDecimal;

public record Purchase(BigDecimal totalPrice, Quantity size, int quantity) {

    Quantity total() {
        return size.multiply(BigDecimal.valueOf(quantity));
    }
}
