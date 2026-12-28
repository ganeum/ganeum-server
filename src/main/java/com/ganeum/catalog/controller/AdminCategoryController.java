package com.ganeum.catalog.controller;

import com.ganeum.account.LoginAccount;
import com.ganeum.catalog.dto.AdminCategoryListResponse;
import com.ganeum.catalog.dto.AdminCategoryResponse;
import com.ganeum.catalog.dto.CategoryCreateRequest;
import com.ganeum.catalog.dto.CategoryUpdateRequest;
import com.ganeum.catalog.service.AdminCatalogService;
import com.ganeum.catalog.service.CatalogEditService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/categories")
@RequiredArgsConstructor
public class AdminCategoryController {

    private final AdminCatalogService adminCatalogService;
    private final CatalogEditService catalogEditService;

    @GetMapping
    public AdminCategoryListResponse getCategories() {
        return adminCatalogService.getCategories();
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public AdminCategoryResponse addCategory(
            @AuthenticationPrincipal LoginAccount admin, @Valid @RequestBody CategoryCreateRequest request) {
        return catalogEditService.addCategory(admin.accountId(), request);
    }

    @PatchMapping("/{categoryId}")
    public AdminCategoryResponse updateCategory(
            @AuthenticationPrincipal LoginAccount admin,
            @PathVariable long categoryId,
            @Valid @RequestBody CategoryUpdateRequest request) {
        return catalogEditService.updateCategory(admin.accountId(), categoryId, request);
    }
}
