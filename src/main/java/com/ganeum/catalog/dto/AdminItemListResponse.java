package com.ganeum.catalog.dto;

import java.util.List;

public record AdminItemListResponse(List<ItemSummary> items, String nextCursor) {

    public record ItemSummary(
            long id,
            String name,
            long categoryId,
            String iconKey,
            String judgeSource,
            String compareUnit,
            int productCount,
            boolean retired,
            List<String> aliases) {}
}
