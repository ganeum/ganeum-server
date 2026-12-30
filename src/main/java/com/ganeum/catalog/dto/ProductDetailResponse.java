package com.ganeum.catalog.dto;

import com.fasterxml.jackson.annotation.JsonUnwrapped;

public record ProductDetailResponse(
        @JsonUnwrapped ProductPriceResponse product, long itemId, Integer priceMin, Integer priceMax) {}
