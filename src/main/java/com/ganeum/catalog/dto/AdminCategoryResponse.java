package com.ganeum.catalog.dto;

import com.ganeum.catalog.entity.Category;
import com.ganeum.catalog.entity.JudgeSource;

public record AdminCategoryResponse(long id, String name, int order, JudgeSource judgeSource, boolean retired) {

    public static AdminCategoryResponse from(Category category) {
        return new AdminCategoryResponse(
                category.getId(),
                category.getName(),
                category.getChipOrder(),
                category.getJudgeSource(),
                category.isRetired());
    }
}
