package com.ganeum.pricecheck.dto;

import com.ganeum.pricecheck.entity.PriceLabel;
import com.ganeum.pricecheck.judgment.Purchase;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.util.Objects;

public record PriceCheckRequest(
        @NotNull Long itemId,
        Long productId,
        @NotNull @Valid PurchaseSize size,
        @Min(1) @Max(99) Integer quantity,
        @NotNull @Min(1) @Max(10_000_000) Integer price,
        PriceLabel priceLabel) {

    public PriceCheckRequest {
        quantity = Objects.requireNonNullElse(quantity, 1);
        priceLabel = Objects.requireNonNullElse(priceLabel, PriceLabel.REGULAR);
    }

    public Purchase toPurchase() {
        return new Purchase(BigDecimal.valueOf(price), size.toQuantity(), quantity);
    }
}
