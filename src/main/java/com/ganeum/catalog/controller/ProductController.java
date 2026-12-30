package com.ganeum.catalog.controller;

import com.ganeum.catalog.dto.ProductDetailResponse;
import com.ganeum.catalog.service.CatalogVersionService;
import com.ganeum.catalog.service.ProductPriceService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/products")
@RequiredArgsConstructor
public class ProductController {

    private final ProductPriceService productPriceService;
    private final CatalogVersionService catalogVersionService;

    @GetMapping("/{productId}")
    public ResponseEntity<ProductDetailResponse> getProduct(@PathVariable long productId) {
        return ResponseEntity.ok()
                .header(CatalogVersionService.HEADER, catalogVersionService.currentVersion())
                .body(productPriceService.getProduct(productId));
    }
}
