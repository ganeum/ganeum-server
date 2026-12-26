package com.ganeum.account.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SignupRequest(
        @NotNull(message = "signupToken을 보내 주세요.") String signupToken,

        @NotNull(message = "닉네임을 입력해 주세요.") @Size(min = 2, max = 12, message = "닉네임은 2~12자로 입력해 주세요.")
        String nickname,

        @Valid CompareDefaults defaults,
        @NotNull(message = "약관에 동의해 주세요.") @Valid Agreements agreements,
        String guestToken) {

    public SignupRequest {
        if (nickname != null) {
            nickname = nickname.strip();
        }
    }

    public record Agreements(
            @AssertTrue(message = "이용약관에 동의해 주세요.") boolean terms,
            @AssertTrue(message = "개인정보 처리방침에 동의해 주세요.") boolean privacy) {}
}
