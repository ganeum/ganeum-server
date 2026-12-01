package com.ganeum.account.dto;

import jakarta.validation.constraints.NotNull;
import java.util.UUID;

public record GuestTokenRequest(
        @NotNull(message = "deviceId를 보내 주세요.") UUID deviceId) {}
