package com.ganeum.catalog.search;

public record SearchResult(
        SearchResultType type,
        MatchType match,
        double score,
        String matchedAlias,
        ItemSummary item,
        ProductSummary product) {

    public record ItemSummary(long id, String name, String iconKey) {}

    public record ProductSummary(long id, String name, String size) {}
}
