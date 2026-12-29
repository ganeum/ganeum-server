package com.ganeum.source.dto;

import java.time.Instant;

public record SourceFetchResponse(
        long id,
        String source,
        String label,
        String status,
        int rowCount,
        int skippedCount,
        String error,
        Instant startedAt,
        Instant finishedAt,
        boolean retryable) {}
