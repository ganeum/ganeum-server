package com.ganeum.account.controller;

import com.ganeum.account.dto.SocialLoginRequest;
import com.ganeum.account.dto.SocialLoginResponse;
import com.ganeum.account.service.SocialLoginService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/auth")
@RequiredArgsConstructor
public class SocialLoginController {

    private final SocialLoginService socialLoginService;

    @PostMapping("/social")
    public SocialLoginResponse login(@Valid @RequestBody SocialLoginRequest request) {
        return socialLoginService.login(request);
    }
}
