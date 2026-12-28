package com.ganeum.catalog.dto;

import com.fasterxml.jackson.annotation.JsonRawValue;
import java.time.Instant;
import java.util.List;

public record CatalogChangeListResponse(List<Change> items, String nextCursor) {

    public record Change(
            long id,
            String version,
            Admin admin,
            String targetType,
            long targetId,
            Long itemId,
            String name,
            String action,
            @JsonRawValue String before,
            @JsonRawValue String after,
            Instant createdAt) {}

    public record Admin(long id, String nickname) {}
}
