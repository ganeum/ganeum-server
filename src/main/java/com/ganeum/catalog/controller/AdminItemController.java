package com.ganeum.catalog.controller;

import com.ganeum.account.LoginAccount;
import com.ganeum.catalog.dto.AdminItemListResponse;
import com.ganeum.catalog.dto.AdminItemResponse;
import com.ganeum.catalog.dto.ItemAliasRequest;
import com.ganeum.catalog.dto.ItemCreateRequest;
import com.ganeum.catalog.dto.ItemSourceCodeCreateRequest;
import com.ganeum.catalog.dto.ItemSourceCodeUpdateRequest;
import com.ganeum.catalog.dto.ItemUpdateRequest;
import com.ganeum.catalog.service.AdminCatalogService;
import com.ganeum.catalog.service.CatalogEditService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import java.net.URI;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

@RestController
@RequestMapping("/api/v1/admin/items")
@RequiredArgsConstructor
public class AdminItemController {

    private final AdminCatalogService adminCatalogService;
    private final CatalogEditService catalogEditService;

    @GetMapping
    public AdminItemListResponse getItems(
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "50") @Min(1) @Max(300) int limit) {
        return adminCatalogService.getItems(cursor, limit);
    }

    @GetMapping("/{itemId}")
    public AdminItemResponse getItem(@PathVariable long itemId) {
        return catalogEditService.getItem(itemId);
    }

    @PostMapping
    public ResponseEntity<AdminItemResponse> addItem(
            @AuthenticationPrincipal LoginAccount admin, @Valid @RequestBody ItemCreateRequest request) {
        AdminItemResponse item = catalogEditService.addItem(admin.accountId(), request);
        URI location = ServletUriComponentsBuilder.fromCurrentRequestUri()
                .path("/{itemId}")
                .buildAndExpand(item.id())
                .toUri();
        return ResponseEntity.created(location).body(item);
    }

    @PatchMapping("/{itemId}")
    public AdminItemResponse updateItem(
            @AuthenticationPrincipal LoginAccount admin,
            @PathVariable long itemId,
            @Valid @RequestBody ItemUpdateRequest request) {
        return catalogEditService.updateItem(admin.accountId(), itemId, request);
    }

    @PostMapping("/{itemId}/aliases")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminItemResponse addAlias(
            @AuthenticationPrincipal LoginAccount admin,
            @PathVariable long itemId,
            @Valid @RequestBody ItemAliasRequest request) {
        return catalogEditService.addAlias(admin.accountId(), itemId, request);
    }

    @DeleteMapping("/{itemId}/aliases/{aliasId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void deleteAlias(
            @AuthenticationPrincipal LoginAccount admin, @PathVariable long itemId, @PathVariable long aliasId) {
        catalogEditService.deleteAlias(admin.accountId(), itemId, aliasId);
    }

    @PostMapping("/{itemId}/source-codes")
    @ResponseStatus(HttpStatus.CREATED)
    public AdminItemResponse addSourceCode(
            @AuthenticationPrincipal LoginAccount admin,
            @PathVariable long itemId,
            @Valid @RequestBody ItemSourceCodeCreateRequest request) {
        return catalogEditService.addSourceCode(admin.accountId(), itemId, request);
    }

    @PatchMapping("/{itemId}/source-codes/{sourceCodeId}")
    public AdminItemResponse updateSourceCode(
            @AuthenticationPrincipal LoginAccount admin,
            @PathVariable long itemId,
            @PathVariable long sourceCodeId,
            @Valid @RequestBody ItemSourceCodeUpdateRequest request) {
        return catalogEditService.updateSourceCode(admin.accountId(), itemId, sourceCodeId, request);
    }
}
