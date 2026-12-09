package com.ganeum.catalog.dto;

public record ItemResponse(
        long id,
        String name,
        long categoryId,
        String iconKey,
        String judgeSource,
        String compareUnit,
        String standardPack,
        int productCount) {}
