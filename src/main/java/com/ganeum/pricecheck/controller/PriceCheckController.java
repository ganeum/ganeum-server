package com.ganeum.pricecheck.controller;

import com.ganeum.account.LoginAccount;
import com.ganeum.pricecheck.dto.ChoiceRequest;
import com.ganeum.pricecheck.dto.PriceCheckRequest;
import com.ganeum.pricecheck.dto.PriceCheckResponse;
import com.ganeum.pricecheck.service.PriceCheckService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/price-checks")
@RequiredArgsConstructor
public class PriceCheckController {

    private final PriceCheckService priceCheckService;

    @PostMapping
    public PriceCheckResponse check(
            @AuthenticationPrincipal LoginAccount account, @Valid @RequestBody PriceCheckRequest request) {
        return priceCheckService.check(account.accountId(), request);
    }

    @PostMapping("/choices")
    public PriceCheckResponse answer(
            @AuthenticationPrincipal LoginAccount account, @Valid @RequestBody ChoiceRequest choice) {
        return priceCheckService.answer(account.accountId(), choice);
    }
}
