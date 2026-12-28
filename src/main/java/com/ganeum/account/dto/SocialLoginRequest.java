package com.ganeum.account.dto;

import com.ganeum.account.entity.SocialProvider;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SocialLoginRequest(
        @NotNull(message = "provider를 보내 주세요.") SocialProvider provider,
        // Authorization 헤더에 그대로 들어가므로 길이와 문자를 제한한다.
        @NotNull(message = "token을 보내 주세요.")
        @Size(max = 4096, message = "token이 너무 길어요.")
        @Pattern(regexp = "[A-Za-z0-9\\-._~+/]+=*", message = "token 형식을 확인해 주세요.")
        String token) {}
