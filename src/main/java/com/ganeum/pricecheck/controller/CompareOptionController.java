package com.ganeum.pricecheck.controller;

import com.ganeum.pricecheck.dto.CompareOptionResponse;
import com.ganeum.pricecheck.service.CompareOptionService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/compare-options")
@RequiredArgsConstructor
public class CompareOptionController {

    private final CompareOptionService compareOptionService;

    @GetMapping
    public CompareOptionResponse getOptions() {
        return compareOptionService.getOptions();
    }
}
