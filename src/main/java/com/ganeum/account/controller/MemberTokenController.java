package com.ganeum.account.controller;

import com.ganeum.account.dto.MemberTokens;
import com.ganeum.account.dto.RefreshTokenRequest;
import com.ganeum.account.service.MemberTokenService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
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
}
