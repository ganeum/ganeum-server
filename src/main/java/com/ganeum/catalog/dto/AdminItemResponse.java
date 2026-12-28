package com.ganeum.catalog.dto;

import java.math.BigDecimal;
import java.util.List;

public record AdminItemResponse(
        long id,
        long categoryId,
        String sourceName,
        String name,
        String judgeSource,
        Compare compare,
        String standardPack,
        String iconKey,
        String trendSource,
        boolean retired,
        List<Alias> aliases,
        List<SourceCode> sourceCodes) {

    public record Compare(BigDecimal amount, String unit, String label) {}

    public record Alias(long id, String alias) {}

    public record SourceCode(long id, String source, String code, String note, String excludedVarieties) {}
}
