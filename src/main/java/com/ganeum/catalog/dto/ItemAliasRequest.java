package com.ganeum.catalog.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ItemAliasRequest(@NotBlank @Size(max = 30) String alias) {

    public ItemAliasRequest {
        alias = RequestText.strip(alias);
    }
}
