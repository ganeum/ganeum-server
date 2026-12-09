package com.ganeum.catalog.controller;

import com.ganeum.catalog.dto.CategoryListResponse;
import com.ganeum.catalog.service.CatalogVersionService;
import com.ganeum.catalog.service.CategoryService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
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
        return ResponseEntity.ok()
                .header(CatalogVersionService.HEADER, catalogVersionService.currentVersion())
                .body(categoryService.getCategories());
    }
}
