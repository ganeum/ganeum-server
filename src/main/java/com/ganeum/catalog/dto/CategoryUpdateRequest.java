package com.ganeum.catalog.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Size;

public record CategoryUpdateRequest(
        @Size(min = 1, max = 20) String name,
        @Min(1) @Max(65535) Integer order,
        Boolean retired) {

    public CategoryUpdateRequest {
        name = RequestText.strip(name);
    }
}
