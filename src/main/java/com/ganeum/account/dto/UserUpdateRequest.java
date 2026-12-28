package com.ganeum.account.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

public record UserUpdateRequest(
        @Size(min = 2, max = 12, message = "닉네임은 2~12자로 입력해 주세요.")
        String nickname,

        @Valid CompareDefaults defaults) {

    public UserUpdateRequest {
        if (nickname != null) {
            nickname = nickname.strip();
        }
    }
}
