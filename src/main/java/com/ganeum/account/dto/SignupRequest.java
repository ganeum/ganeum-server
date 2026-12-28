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

    // boolean으로 바꾸면 값이 빠졌을 때 검증하기 전에 JSON 변환에서 실패해, 어느 약관이 빠졌는지 알려 주지 못한다.
    public record Agreements(
            @NotNull(message = "이용약관에 동의해 주세요.") @AssertTrue(message = "이용약관에 동의해 주세요.")
            Boolean terms,

            @NotNull(message = "개인정보 처리방침에 동의해 주세요.") @AssertTrue(message = "개인정보 처리방침에 동의해 주세요.")
            Boolean privacy) {}
}
