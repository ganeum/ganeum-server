package com.ganeum.catalog.dto;

import com.ganeum.catalog.repository.projection.CategoryItemCount;

public record CategoryResponse(long id, String name, int order, long itemCount) {

    public static CategoryResponse from(CategoryItemCount categoryItemCount) {
        return new CategoryResponse(
                categoryItemCount.id(),
                categoryItemCount.name(),
                categoryItemCount.chipOrder(),
                categoryItemCount.itemCount());
    }
}
