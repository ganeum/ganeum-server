package com.ganeum.catalog.dto;

import com.ganeum.catalog.entity.Item;

public record ItemResponse(
        long id,
        String name,
        long categoryId,
        String iconKey,
        String judgeSource,
        String compareUnit,
        String standardPack,
        long productCount) {

    public static ItemResponse of(Item item, long productCount) {
        return new ItemResponse(
                item.getId(),
                item.getDisplayName(),
                item.getCategoryId(),
                item.getIconKey(),
                item.getJudgeSource().name(),
                item.getCompareLabel(),
                item.getStandardPack(),
                productCount);
    }
}
