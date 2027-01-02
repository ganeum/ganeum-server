package com.ganeum.pricecheck.dto;

import com.ganeum.catalog.Quantity;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;

// 범위는 price_check의 DECIMAL(10,2), CHECK와 같아야 한다.
public record PurchaseSize(
        @NotNull @Positive @Digits(integer = 8, fraction = 2)
        BigDecimal amount,

        @NotNull @Pattern(regexp = "G|KG|ML|L|EA|M") String unit) {

    Quantity toQuantity() {
        return Quantity.of(amount, unit);
    }
}
