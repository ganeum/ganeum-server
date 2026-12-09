package com.ganeum.catalog.dto;

import com.ganeum.catalog.search.SearchResult;
import java.util.List;

public record SearchResponse(List<SearchResult> items) {}
