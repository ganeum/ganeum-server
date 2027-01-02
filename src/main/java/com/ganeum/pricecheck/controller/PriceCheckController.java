package com.ganeum.pricecheck.controller;

import com.ganeum.account.LoginAccount;
import com.ganeum.pricecheck.dto.ChoiceRequest;
import com.ganeum.pricecheck.dto.PriceCheckListResponse;
import com.ganeum.pricecheck.dto.PriceCheckRequest;
import com.ganeum.pricecheck.dto.PriceCheckResponse;
import com.ganeum.pricecheck.dto.PriceCheckResult;
import com.ganeum.pricecheck.service.PriceCheckHistoryService;
import com.ganeum.pricecheck.service.PriceCheckService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

@RestController
@RequestMapping("/api/v1/price-checks")
@RequiredArgsConstructor
public class PriceCheckController {

    private final PriceCheckService priceCheckService;
    private final PriceCheckHistoryService priceCheckHistoryService;

    @PostMapping
    public ResponseEntity<PriceCheckResponse> check(
            @AuthenticationPrincipal LoginAccount account,
            @RequestHeader("Idempotency-Key") String idempotencyKey,
            @Valid @RequestBody PriceCheckRequest request) {
        PriceCheckResult result = priceCheckService.check(account.accountId(), idempotencyKey, request);
        return ResponseEntity.ok()
                .header("X-RateLimit-Remaining", String.valueOf(result.remainingToday()))
                .body(result.response());
    }

    @PostMapping("/choices")
    public PriceCheckResponse answer(
            @AuthenticationPrincipal LoginAccount account, @Valid @RequestBody ChoiceRequest choice) {
        return priceCheckService.answer(account.accountId(), choice);
    }

    @GetMapping("/{id}")
    public JsonNode getPriceCheck(@AuthenticationPrincipal LoginAccount account, @PathVariable long id) {
        return priceCheckHistoryService.getPriceCheck(account.accountId(), id);
    }

    @GetMapping
    public PriceCheckListResponse getPriceChecks(
            @AuthenticationPrincipal LoginAccount account,
            @RequestParam(required = false) String cursor,
            @RequestParam(defaultValue = "20") @Min(1) @Max(100) int limit) {
        return priceCheckHistoryService.getPriceChecks(account.accountId(), cursor, limit);
    }

    @DeleteMapping
    public ResponseEntity<Void> deletePriceChecks(@AuthenticationPrincipal LoginAccount account) {
        priceCheckHistoryService.deletePriceChecks(account.accountId());
        return ResponseEntity.noContent().build();
    }
}
