package com.ganeum.account.controller;

import com.ganeum.account.LoginAccount;
import com.ganeum.account.dto.UserResponse;
import com.ganeum.account.service.UserService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/users/me")
@RequiredArgsConstructor
public class UserController {

    private final UserService userService;

    @GetMapping
    public UserResponse getMe(@AuthenticationPrincipal LoginAccount account) {
        return userService.getUser(account.accountId());
    }
}
