package com.ganeum.catalog.controller;

import com.ganeum.catalog.dto.SearchResponse;
import com.ganeum.catalog.service.CatalogSearchService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/search")
@RequiredArgsConstructor
public class SearchController {

    private final CatalogSearchService catalogSearchService;

    @GetMapping
    public SearchResponse search(
            @RequestParam(name = "q", defaultValue = "") @NotBlank @Size(max = 50) String query,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(defaultValue = "20") @Min(1) @Max(50) int limit) {
        return catalogSearchService.search(query, categoryId, limit);
    }
}
