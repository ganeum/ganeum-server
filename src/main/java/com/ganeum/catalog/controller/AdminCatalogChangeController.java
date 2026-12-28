package com.ganeum.catalog.controller;

import com.ganeum.catalog.dto.CatalogChangeListResponse;
import com.ganeum.catalog.entity.CatalogTargetType;
import com.ganeum.catalog.service.CatalogChangeService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/catalog-changes")
@RequiredArgsConstructor
public class AdminCatalogChangeController {

    private final CatalogChangeService catalogChangeService;

    @GetMapping
    public CatalogChangeListResponse getChanges(
            @RequestParam(required = false) CatalogTargetType targetType,
            @RequestParam(required = false) Long itemId,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit) {
        return catalogChangeService.getChanges(targetType, itemId, cursor, limit);
    }
}
