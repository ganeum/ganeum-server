package com.ganeum.source.controller;

import com.ganeum.source.dto.PriceSourceListResponse;
import com.ganeum.source.dto.SourceFetchListResponse;
import com.ganeum.source.dto.SourceFetchResponse;
import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.entity.FetchStatus;
import com.ganeum.source.service.SourceFetchAdminService;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
@RequiredArgsConstructor
public class AdminSourceFetchController {

    private final SourceFetchAdminService sourceFetchAdminService;

    @GetMapping("/price-sources")
    public PriceSourceListResponse getSources() {
        return sourceFetchAdminService.getSources();
    }

    @GetMapping("/source-fetches")
    public SourceFetchListResponse getFetches(
            @RequestParam(required = false) FetchSource source,
            @RequestParam(required = false) FetchStatus status,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit) {
        return sourceFetchAdminService.getFetches(source, status, cursor, limit);
    }

    @PostMapping("/source-fetches/{fetchId}/retry")
    @ResponseStatus(HttpStatus.ACCEPTED)
    public SourceFetchResponse retry(@PathVariable long fetchId) {
        return sourceFetchAdminService.retry(fetchId);
    }
}
