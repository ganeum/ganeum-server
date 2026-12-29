package com.ganeum.catalog.dto;

import java.util.List;

public record AdminCategoryListResponse(List<CategorySummary> items) {

    public record CategorySummary(
            long id, String name, int order, String judgeSource, boolean retired, int itemCount) {}
}
