package com.ganeum.catalog.dto;

import java.util.List;

public record ProductListResponse(List<ProductPriceResponse> items, String nextCursor) {}
