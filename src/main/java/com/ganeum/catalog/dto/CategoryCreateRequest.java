package com.ganeum.catalog.dto;

import com.ganeum.catalog.entity.JudgeSource;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CategoryCreateRequest(
        @NotBlank @Size(max = 20) String name,
        // 최대값은 category.chip_order(SMALLINT UNSIGNED)에 담을 수 있는 가장 큰 수다.
        @NotNull @Min(1) @Max(65535) Integer order,
        @NotNull JudgeSource judgeSource) {

    public CategoryCreateRequest {
        name = RequestText.strip(name);
    }
}
