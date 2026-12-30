package com.ganeum.source.dto;

import java.time.LocalDate;
import java.util.List;

public record SourceGuideResponse(List<Source> items) {

    public record Source(
            String source,
            String name,
            String provider,
            String use,
            String refresh,
            LocalDate latestDate,
            boolean delayed,
            String attribution) {}
}
