package com.ganeum.catalog.dto;

import com.ganeum.catalog.entity.TrendSource;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

public record ItemUpdateRequest(
        @Size(min = 1, max = 50) String name,
        @Valid CompareBasis compare,
        @Size(min = 1, max = 30) String iconKey,
        TrendSource trendSource,
        Boolean retired) {

    public ItemUpdateRequest {
        name = RequestText.strip(name);
        iconKey = RequestText.strip(iconKey);
    }

    public boolean changesPricing() {
        return compare != null || trendSource != null || retired != null;
    }
}
