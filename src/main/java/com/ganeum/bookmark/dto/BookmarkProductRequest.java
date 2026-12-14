package com.ganeum.bookmark.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

public record BookmarkProductRequest(
        @NotNull Long productId, @Min(1) @Max(99) Integer quantity) {

    public int quantityOrDefault() {
        if (quantity == null) {
            return 1;
        }
        return quantity;
    }
}
