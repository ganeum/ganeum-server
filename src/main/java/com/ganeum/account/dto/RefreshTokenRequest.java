package com.ganeum.account.dto;

import jakarta.validation.constraints.NotNull;

public record RefreshTokenRequest(
        @NotNull(message = "refreshToken을 보내 주세요.") String refreshToken) {}
