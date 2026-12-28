package com.ganeum.account.controller;

import static com.ganeum.global.jooq.Tables.ACCOUNT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.SocialApiStub;
import com.ganeum.SocialApiStub.ReceivedRequest;
import com.ganeum.account.entity.RefreshToken;
import com.ganeum.account.repository.command.AccountRepository;
import com.ganeum.account.repository.command.RefreshTokenRepository;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class SocialLoginApiTest extends IntegrationTestSupport {

    static final long MEMBER_NUMBER = 4123456789L;
    static final String MEMBER_ONLY_ENDPOINT = "/api/v1/users/me";

    @Autowired
    AccountRepository accountRepository;

    @Autowired
    RefreshTokenRepository refreshTokenRepository;

    @Test
    @DisplayName("처음 로그인하면 계정을 만들지 않고 가입용 토큰을 돌려준다")
    void firstLoginRequiresSignup() throws Exception {
        // given
        kakaoAcceptsToken();
        SOCIAL_API.respond(SocialApiStub.KAKAO_USER_INFO, 200, """
                {"id": 4123456789, "kakao_account": {
                  "email": "bear@kakao.com", "is_email_valid": true, "is_email_verified": true}}
                """);

        // when
        ResultActions response = login("KAKAO", "kakao-token");

        // then
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.status").value("SIGNUP_REQUIRED"))
                .andExpect(jsonPath("$.data.signupToken").isNotEmpty())
                .andExpect(jsonPath("$.data.email").value("bear@kakao.com"))
                .andExpect(jsonPath("$.data.accessToken").doesNotExist())
                .andExpect(jsonPath("$.data.user").doesNotExist());

        assertThat(accountRepository.count()).isZero();
        assertThat(refreshTokenRepository.count()).isZero();
    }

    @Test
    @DisplayName("가입한 회원은 가늠 토큰과 회원 정보를 받고, 그 토큰으로 회원 전용 API를 부를 수 있다")
    void memberSignsIn() throws Exception {
        // given
        Long memberId = saveKakaoMember();
        kakaoAcceptsToken();

        // when: 로그인한다
        ResultActions loginResponse = login("KAKAO", "kakao-token");

        // then
        String responseBody = loginResponse
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SIGNED_IN"))
                .andExpect(jsonPath("$.data.signupToken").doesNotExist())
                .andExpect(jsonPath("$.data.user.id").value(memberId))
                .andExpect(jsonPath("$.data.user.nickname").value("장보는곰"))
                .andExpect(jsonPath("$.data.user.provider").value("KAKAO"))
                .andExpect(jsonPath("$.data.user.email").value("bear@kakao.com"))
                .andExpect(jsonPath("$.data.user.defaults.region").value("NATIONAL"))
                .andExpect(jsonPath("$.data.user.defaults.channel").value("OFFLINE"))
                .andExpect(jsonPath("$.data.user.defaults.period").value("3M"))
                .andExpect(jsonPath("$.data.user.createdAt").value("2026-11-24T10:20:00+09:00"))
                .andExpect(jsonPath("$.data.user.plan").value("FREE"))
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertThat(SOCIAL_API.receivedRequests())
                .extracting(ReceivedRequest::path)
                .containsExactly(SocialApiStub.KAKAO_TOKEN_INFO);
        assertThat(refreshTokenRepository.findAll())
                .singleElement()
                .extracting(RefreshToken::getAccountId)
                .isEqualTo(memberId);

        // when: 받은 access 토큰으로 회원 전용 API를 부른다
        String accessToken = JsonPath.read(responseBody, "$.data.accessToken");
        ResultActions memberOnlyResponse =
                mockMvc.perform(get(MEMBER_ONLY_ENDPOINT).header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken));

        // then
        memberOnlyResponse
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(memberId));
    }

    @Test
    @DisplayName("카카오가 토큰을 거절하면 401이다")
    void rejectedTokenIsUnauthorized() throws Exception {
        // given
        SOCIAL_API.respond(SocialApiStub.KAKAO_TOKEN_INFO, 401, """
                {"msg": "this access token does not exist", "code": -401}
                """);

        // when
        ResultActions response = login("KAKAO", "wrong-token");

        // then
        response.andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("ERR_SOCIAL_TOKEN_INVALID"));
    }

    @Test
    @DisplayName("카카오에 장애가 나면 503이다")
    void kakaoFailureIsServiceUnavailable() throws Exception {
        // given
        SOCIAL_API.respond(SocialApiStub.KAKAO_TOKEN_INFO, 400, """
                {"msg": "internal error", "code": -1}
                """);

        // when
        ResultActions response = login("KAKAO", "kakao-token");

        // then
        response.andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("ERR_SOCIAL_UNAVAILABLE"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "한글토큰", "token\\r\\nX-Injected: 1", "two words"})
    @DisplayName("헤더에 넣을 수 없는 토큰은 카카오에 보내지 않고 400으로 답한다")
    void malformedTokenIsNotSentToKakao(String token) throws Exception {
        // when
        ResultActions response = login("KAKAO", token);

        // then
        response.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ERR_VALIDATION"))
                .andExpect(jsonPath("$.errors[0].field").value("token"));

        assertThat(SOCIAL_API.receivedRequests()).isEmpty();
    }

    @Test
    @DisplayName("너무 긴 토큰은 카카오에 보내지 않고 400으로 답한다")
    void tooLongTokenIsNotSentToKakao() throws Exception {
        // when
        ResultActions response = login("KAKAO", "a".repeat(4097));

        // then
        response.andExpect(status().isBadRequest());
        assertThat(SOCIAL_API.receivedRequests()).isEmpty();
    }

    @Test
    @DisplayName("지원하지 않는 소셜 서비스는 400이다")
    void unsupportedProviderIsValidationError() throws Exception {
        // when
        ResultActions response = login("NAVER", "token");

        // then
        response.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("ERR_VALIDATION"));
    }

    @Test
    @DisplayName("Google ID 토큰으로 처음 로그인하면 가입용 토큰을, 가입한 뒤에는 가늠 토큰을 받는다")
    void googleAccountSignsUpAndSignsIn() throws Exception {
        // given
        SOCIAL_API.respond(SocialApiStub.GOOGLE_JWK_SET, 200, ID_TOKENS.jwkSetJson());
        String idToken = ID_TOKENS.issue(claims -> claims.issuer("https://accounts.google.com")
                .audience(GOOGLE_CLIENT_ID)
                .subject("google-subject")
                .claim("email", "bear@gmail.com")
                .claim("email_verified", true));

        // when: 처음 로그인한다
        ResultActions firstResponse = login("GOOGLE", idToken);

        // then
        firstResponse
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SIGNUP_REQUIRED"))
                .andExpect(jsonPath("$.data.email").value("bear@gmail.com"));

        // when: 가입한 뒤 다시 로그인한다
        signUp(firstResponse).andExpect(status().isCreated());
        ResultActions secondResponse = login("GOOGLE", idToken);

        // then
        secondResponse
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SIGNED_IN"))
                .andExpect(jsonPath("$.data.user.provider").value("GOOGLE"));
    }

    @Test
    @DisplayName("Apple이 이메일을 주지 않아도 가입하고 로그인할 수 있다")
    void appleAccountWithoutEmailSignsUpAndSignsIn() throws Exception {
        // given
        SOCIAL_API.respond(SocialApiStub.APPLE_JWK_SET, 200, ID_TOKENS.jwkSetJson());
        String idToken = ID_TOKENS.issue(claims -> claims.issuer("https://appleid.apple.com")
                .audience("com.ganeum.ios")
                .subject("apple-subject"));

        // when: 처음 로그인한다
        ResultActions firstResponse = login("APPLE", idToken);

        // then
        firstResponse
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SIGNUP_REQUIRED"))
                .andExpect(jsonPath("$.data.email").doesNotExist());

        // when: 가입한 뒤 다시 로그인한다
        signUp(firstResponse).andExpect(status().isCreated());
        ResultActions secondResponse = login("APPLE", idToken);

        // then
        secondResponse
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("SIGNED_IN"))
                .andExpect(jsonPath("$.data.user.provider").value("APPLE"))
                .andExpect(jsonPath("$.data.user.email").isEmpty());
    }

    private ResultActions signUp(ResultActions loginResponse) throws Exception {
        String signupToken =
                JsonPath.read(loginResponse.andReturn().getResponse().getContentAsString(), "$.data.signupToken");
        return mockMvc.perform(post("/api/v1/auth/signup")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"signupToken": "%s", "nickname": "장보는곰", "agreements": {"terms": true, "privacy": true}}
                        """.formatted(signupToken)));
    }

    private static void kakaoAcceptsToken() {
        SOCIAL_API.respond(SocialApiStub.KAKAO_TOKEN_INFO, 200, """
                {"id": %d, "expires_in": 7199, "app_id": %d}
                """.formatted(MEMBER_NUMBER, KAKAO_APP_ID));
    }

    private Long saveKakaoMember() {
        LocalDateTime joinedAt = LocalDateTime.of(2026, 11, 24, 1, 20);
        return dslContext
                .insertInto(ACCOUNT)
                .set(ACCOUNT.KIND, "MEMBER")
                .set(ACCOUNT.PROVIDER, "KAKAO")
                .set(ACCOUNT.PROVIDER_SUBJECT, Long.toString(MEMBER_NUMBER))
                .set(ACCOUNT.NICKNAME, "장보는곰")
                .set(ACCOUNT.EMAIL, "bear@kakao.com")
                .set(ACCOUNT.CREATED_AT, joinedAt)
                .set(ACCOUNT.JOINED_AT, joinedAt)
                .set(ACCOUNT.UPDATED_AT, joinedAt)
                .returning(ACCOUNT.ID)
                .fetchOne(ACCOUNT.ID);
    }

    private ResultActions login(String provider, String token) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/social")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"provider": "%s", "token": "%s"}
                        """.formatted(provider, token)));
    }
}
