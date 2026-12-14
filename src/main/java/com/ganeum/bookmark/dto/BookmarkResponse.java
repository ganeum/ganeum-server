package com.ganeum.bookmark.dto;

import java.time.Instant;

public record BookmarkResponse(
        BookmarkType type,
        long id,
        String label,
        ItemSummary item,
        ProductSummary product,
        BookmarkSize size,
        int quantity,
        boolean retired,
        Instant createdAt) {

    public record ItemSummary(long id, String name, String iconKey) {}

    public record ProductSummary(long id, String name) {}
}
