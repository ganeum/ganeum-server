package com.ganeum.catalog.dto;

import com.ganeum.catalog.entity.JudgeSource;
import com.ganeum.catalog.entity.TrendSource;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ItemCreateRequest(
        @NotNull Long categoryId,
        @NotBlank @Size(max = 50) String sourceName,
        @NotBlank @Size(max = 50) String name,
        @NotNull JudgeSource judgeSource,
        @NotNull @Valid CompareBasis compare,
        @Size(min = 1, max = 20) String standardPack,
        @Size(min = 1, max = 30) String iconKey,
        TrendSource trendSource) {

    public ItemCreateRequest {
        sourceName = RequestText.strip(sourceName);
        name = RequestText.strip(name);
        standardPack = RequestText.strip(standardPack);
        iconKey = RequestText.strip(iconKey);
        if (trendSource == null) {
            trendSource = TrendSource.NONE;
        }
    }
}
