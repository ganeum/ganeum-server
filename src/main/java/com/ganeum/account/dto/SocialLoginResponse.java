package com.ganeum.account.dto;

import com.fasterxml.jackson.annotation.JsonInclude;

@JsonInclude(JsonInclude.Include.NON_NULL)
public record SocialLoginResponse(
        SocialLoginStatus status,
        String accessToken,
        String refreshToken,
        UserResponse user,
        String signupToken,
        String email) {

    public static SocialLoginResponse signedIn(MemberTokens tokens, UserResponse user) {
        return new SocialLoginResponse(
                SocialLoginStatus.SIGNED_IN, tokens.accessToken(), tokens.refreshToken(), user, null, null);
    }

    public static SocialLoginResponse signupRequired(String signupToken, String email) {
        return new SocialLoginResponse(SocialLoginStatus.SIGNUP_REQUIRED, null, null, null, signupToken, email);
    }
}
