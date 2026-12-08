package com.ganeum.catalog.controller;

import com.ganeum.catalog.dto.CategoryListResponse;
import com.ganeum.catalog.service.CatalogVersionService;
import com.ganeum.catalog.service.CategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.http.ResponseEntity.BodyBuilder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/categories")
@RequiredArgsConstructor
public class CategoryController {

    private final CategoryService categoryService;
    private final CatalogVersionService catalogVersionService;

    @GetMapping
    public ResponseEntity<CategoryListResponse> getCategories() {
        BodyBuilder response = ResponseEntity.ok();
        catalogVersionService
                .currentVersion()
                .ifPresent(version -> response.header(CatalogVersionService.HEADER, version));
        return response.body(categoryService.getCategories());
    }
}
