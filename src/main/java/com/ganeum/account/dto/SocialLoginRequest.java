package com.ganeum.account.dto;

import com.ganeum.account.entity.SocialProvider;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SocialLoginRequest(
        @NotNull(message = "provider를 보내 주세요.") SocialProvider provider,
        // 카카오에 보내는 Authorization 헤더에 그대로 들어간다. 헤더가 너무 길면 카카오는 401 대신 400으로 답한다.
        @NotNull(message = "token을 보내 주세요.")
        @Size(max = 4096, message = "token이 너무 길어요.")
        @Pattern(regexp = "[A-Za-z0-9\\-._~+/]+=*", message = "token 형식을 확인해 주세요.")
        String token) {}
