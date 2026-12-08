package com.ganeum.catalog.dto;

import com.ganeum.catalog.repository.CategoryItemCount;

public record CategoryResponse(long id, String name, int order, long itemCount) {

    public static CategoryResponse from(CategoryItemCount row) {
        return new CategoryResponse(row.id(), row.name(), row.chipOrder(), row.itemCount());
    }
}
