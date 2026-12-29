package com.ganeum.source.dto;

import java.util.List;

public record SourceFetchListResponse(List<SourceFetchResponse> items, String nextCursor) {}
