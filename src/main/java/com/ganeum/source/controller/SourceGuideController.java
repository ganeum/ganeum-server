package com.ganeum.source.controller;

import com.ganeum.source.dto.SourceGuideResponse;
import com.ganeum.source.service.SourceGuideService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/sources")
@RequiredArgsConstructor
public class SourceGuideController {

    private final SourceGuideService sourceGuideService;

    @GetMapping
    public SourceGuideResponse getSources() {
        return sourceGuideService.getSources();
    }
}
