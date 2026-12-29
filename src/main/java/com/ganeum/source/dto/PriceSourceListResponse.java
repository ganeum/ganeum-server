package com.ganeum.source.dto;

import java.util.List;

public record PriceSourceListResponse(List<PriceSource> items) {

    public record PriceSource(
            String source, String name, String use, String refresh, String latestDate, SourceFetchResponse lastFetch) {}
}
