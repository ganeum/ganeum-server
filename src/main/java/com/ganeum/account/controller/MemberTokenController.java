package com.ganeum.account.controller;

import com.ganeum.account.LoginAccount;
import com.ganeum.account.dto.MemberTokens;
import com.ganeum.account.dto.RefreshTokenRequest;
import com.ganeum.account.service.MemberTokenService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class MemberTokenController {

    private final MemberTokenService memberTokenService;

    @PostMapping("/refresh")
    public MemberTokens refresh(@Valid @RequestBody RefreshTokenRequest request) {
        return memberTokenService.refreshTokens(request.refreshToken());
    }

    @PostMapping("/logout")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void logout(@AuthenticationPrincipal LoginAccount account, @Valid @RequestBody RefreshTokenRequest request) {
        memberTokenService.revokeTokens(account.accountId(), request.refreshToken());
    }
}
