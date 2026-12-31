package com.ganeum.catalog.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record ItemDetailResponse(ItemSummary item, Reference reference, TrendKind trend) {

    public record ItemSummary(
            long id,
            String name,
            List<String> aliases,
            long categoryId,
            String iconKey,
            String judgeSource,
            String compareUnit,
            String standardPack,
            int productCount) {

        public static ItemSummary of(ItemResponse item, List<String> aliases) {
            return new ItemSummary(
                    item.id(),
                    item.name(),
                    aliases,
                    item.categoryId(),
                    item.iconKey(),
                    item.judgeSource(),
                    item.compareUnit(),
                    item.standardPack(),
                    item.productCount());
        }
    }

    public record Reference(
            ReferenceKind kind,
            String unitLabel,
            Long price,
            BigDecimal bandPct,
            Long cheapAtMost,
            Long expensiveAtLeast,
            Long low,
            Long high,
            String source,
            LocalDate asOf,
            Sample sample) {}

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record Sample(Integer stores, Integer regions, Integer products) {

        public static Sample of(String kind, int count) {
            return switch (kind) {
                case "MARKETS" -> new Sample(count, null, null);
                case "REGIONS" -> new Sample(null, count, null);
                case "PRODUCTS" -> new Sample(null, null, count);
                default -> throw new IllegalArgumentException("모르는 표본 종류: " + kind);
            };
        }
    }
}
