package com.ganeum.catalog.dto;

import java.util.List;

public record ItemListResponse(List<ItemResponse> items, String nextCursor) {}
