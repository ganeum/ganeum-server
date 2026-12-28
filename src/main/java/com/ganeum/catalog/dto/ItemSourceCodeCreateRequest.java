package com.ganeum.catalog.dto;

import com.ganeum.catalog.entity.ItemSource;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ItemSourceCodeCreateRequest(
        @NotNull ItemSource source,
        @NotBlank @Size(max = 30) String code,
        @Size(max = 100) String note,
        @Size(max = 100) String excludedVarieties) {

    public ItemSourceCodeCreateRequest {
        code = RequestText.strip(code);
        note = RequestText.strip(note);
        excludedVarieties = RequestText.strip(excludedVarieties);
    }
}
