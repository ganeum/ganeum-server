package com.ganeum.pricecheck.dto;

import com.ganeum.catalog.ProductName;
import com.ganeum.pricecheck.entity.PriceLabel;
import com.ganeum.pricecheck.judgment.Purchase;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.Objects;

public record PriceCheckRequest(
        @NotNull Long itemId,
        Long productId,
        Boolean notListed,
        @Size(max = 60) String productName,
        @NotNull @Valid PurchaseSize size,
        @Min(1) @Max(99) Integer quantity,
        @NotNull @Min(1) @Max(10_000_000) Integer price,
        PriceLabel priceLabel) {

    public PriceCheckRequest {
        notListed = Objects.requireNonNullElse(notListed, false);
        quantity = Objects.requireNonNullElse(quantity, 1);
        priceLabel = Objects.requireNonNullElse(priceLabel, PriceLabel.REGULAR);
    }

    public boolean lacksProduct() {
        return productId == null && !notListed;
    }

    public String cleanProductName() {
        if (productName == null) {
            return "";
        }
        return ProductName.of(productName).cleanName();
    }

    public PriceCheckRequest withProduct(long chosenProductId) {
        return new PriceCheckRequest(itemId, chosenProductId, false, null, size, quantity, price, priceLabel);
    }

    public PriceCheckRequest withoutListedProduct(String unlistedName) {
        String name = productName;
        if (unlistedName != null) {
            name = unlistedName;
        }
        return new PriceCheckRequest(itemId, null, true, name, size, quantity, price, priceLabel);
    }

    public Purchase toPurchase() {
        return new Purchase(BigDecimal.valueOf(price), size.toQuantity(), quantity);
    }
}
