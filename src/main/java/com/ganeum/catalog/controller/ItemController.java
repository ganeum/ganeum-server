package com.ganeum.catalog.controller;

import com.ganeum.catalog.dto.ItemDetailResponse;
import com.ganeum.catalog.dto.ItemListResponse;
import com.ganeum.catalog.dto.ProductListResponse;
import com.ganeum.catalog.dto.ProductSort;
import com.ganeum.catalog.service.CatalogVersionService;
import com.ganeum.catalog.service.ItemDetailService;
import com.ganeum.catalog.service.ItemService;
import com.ganeum.catalog.service.ProductPriceService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/items")
@RequiredArgsConstructor
public class ItemController {

    private final ItemService itemService;
    private final ItemDetailService itemDetailService;
    private final ProductPriceService productPriceService;
    private final CatalogVersionService catalogVersionService;

    // limit 최대 300: 사용 중인 품목 232개를 한번에 받을수 있게
    @GetMapping
    public ResponseEntity<ItemListResponse> getItems(
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "50") @Min(1) @Max(300) int limit) {
        return ResponseEntity.ok()
                .header(CatalogVersionService.HEADER, catalogVersionService.currentVersion())
                .body(itemService.getItems(categoryId, cursor, limit));
    }

    @GetMapping("/{itemId}")
    public ResponseEntity<ItemDetailResponse> getItem(
            @PathVariable long itemId, @RequestParam(required = false) String size) {
        return ResponseEntity.ok()
                .header(CatalogVersionService.HEADER, catalogVersionService.currentVersion())
                .body(itemDetailService.getItem(itemId, size));
    }

    @GetMapping("/{itemId}/products")
    public ResponseEntity<ProductListResponse> getProducts(
            @PathVariable long itemId,
            @RequestParam(defaultValue = "STORES") ProductSort sort,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit) {
        return ResponseEntity.ok()
                .header(CatalogVersionService.HEADER, catalogVersionService.currentVersion())
                .body(productPriceService.getProducts(itemId, sort, cursor, limit));
    }
}
