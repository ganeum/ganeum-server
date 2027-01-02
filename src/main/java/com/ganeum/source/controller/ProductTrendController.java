package com.ganeum.source.controller;

import com.ganeum.source.dto.TrendResponse;
import com.ganeum.source.service.ProductTrendService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/products/{productId}/trend")
@RequiredArgsConstructor
public class ProductTrendController {

    private final ProductTrendService productTrendService;

    @GetMapping
    public TrendResponse getTrend(@PathVariable long productId, @RequestParam(defaultValue = "1Y") String period) {
        return productTrendService.getTrend(productId, period);
    }
}
