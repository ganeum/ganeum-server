package com.ganeum.account.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.account.MemberFixture;
import com.ganeum.account.entity.Account;
import com.ganeum.account.repository.command.AccountRepository;
import com.ganeum.account.service.AccessTokenService;
import com.ganeum.account.service.MemberTokenService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

// TOKEN_REQUIRED_ENDPOINT에는 아직 컨트롤러가 없다. Spring Security는 컨트롤러를 찾기 전에 인증부터 확인하므로
// 인증에서 막히면 401이, 통과하면 404가 온다. 컨트롤러가 생기면 기대하는 응답을 고쳐야 한다.
class AuthenticationTest extends IntegrationTestSupport {

    static final String TOKEN_REQUIRED_ENDPOINT = "/api/v1/price-checks";
    static final String MEMBER_ONLY_ENDPOINT = "/api/v1/users/me";
    static final Long MEMBER_ID = 7L;
    static final String ATTACKER_JWT_SECRET = "attacker-jwt-secret-that-is-32-bytes-long";

    @Autowired
    AccountRepository accountRepository;

    @Autowired
    MemberTokenService memberTokenService;

    @BeforeEach
    void saveMember() {
        MemberFixture.save(dslContext, MEMBER_ID);
    }

    @Test
    void requestWithoutTokenIsUnauthenticated() throws Exception {
        // when
        ResultActions response = mockMvc.perform(get(TOKEN_REQUIRED_ENDPOINT));

        // then
        response.andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("ERR_UNAUTHENTICATED"))
                .andExpect(jsonPath("$.instance").value(TOKEN_REQUIRED_ENDPOINT));
    }

    @Test
    void guestTokenPassesAuthentication() throws Exception {
        // given
        String guestToken = issueGuestToken();

        // when
        ResultActions response =
                mockMvc.perform(get(TOKEN_REQUIRED_ENDPOINT).header(HttpHeaders.AUTHORIZATION, "Bearer " + guestToken));

        // then
        response.andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("ERR_NOT_FOUND"));
    }

    @Test
    void expiredGuestTokenIsUnauthenticated() throws Exception {
        // given
        String expiredGuestToken = "gst_expired-token";
        accountRepository.save(Account.createGuest(
                sha256(expiredGuestToken), UUID.randomUUID(), Instant.now().minusSeconds(1)));

        // when
        ResultActions response = mockMvc.perform(
                get(TOKEN_REQUIRED_ENDPOINT).header(HttpHeaders.AUTHORIZATION, "Bearer " + expiredGuestToken));

        // then
        response.andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ERR_UNAUTHENTICATED"));
    }

    @Test
    void unknownTokenIsUnauthenticated() throws Exception {
        // when
        ResultActions response =
                mockMvc.perform(get(TOKEN_REQUIRED_ENDPOINT).header(HttpHeaders.AUTHORIZATION, "Bearer gst_nobody"));

        // then
        response.andExpect(status().isUnauthorized());
    }

    @Test
    void guestCannotCallMemberOnlyApi() throws Exception {
        // given
        String guestToken = issueGuestToken();

        // when
        ResultActions response =
                mockMvc.perform(get(MEMBER_ONLY_ENDPOINT).header(HttpHeaders.AUTHORIZATION, "Bearer " + guestToken));

        // then
        response.andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("ERR_FORBIDDEN"));
    }

    @Test
    @DisplayName("회원의 access 토큰으로 회원 전용 경로를 부를 수 있다")
    void memberAccessTokenPassesMemberOnlyPath() throws Exception {
        // given
        String accessToken = memberTokenService.issueTokens(MEMBER_ID).accessToken();

        // when
        ResultActions response =
                mockMvc.perform(get(MEMBER_ONLY_ENDPOINT).header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken));

        // then
        response.andExpect(status().isOk()).andExpect(jsonPath("$.data.id").value(MEMBER_ID));
    }

    @Test
    @DisplayName("access 토큰은 발급한 지 1시간이 되기 전까지 쓸 수 있고, 지나면 401이다")
    void accessTokenExpiresAfterOneHour() throws Exception {
        // given
        String tokenIssued59MinutesAgo = createAccessTokenIssuedAgo(Duration.ofMinutes(59), JWT_SECRET);
        String tokenIssuedOverOneHourAgo =
                createAccessTokenIssuedAgo(Duration.ofMinutes(60).plusSeconds(1), JWT_SECRET);

        // when
        ResultActions responseAt59Minutes = mockMvc.perform(
                get(MEMBER_ONLY_ENDPOINT).header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenIssued59MinutesAgo));
        ResultActions responseAfterOneHour = mockMvc.perform(
                get(MEMBER_ONLY_ENDPOINT).header(HttpHeaders.AUTHORIZATION, "Bearer " + tokenIssuedOverOneHourAgo));

        // then
        responseAt59Minutes.andExpect(status().isOk());
        responseAfterOneHour
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ERR_UNAUTHENTICATED"));
    }

    @Test
    @DisplayName("다른 키로 서명한 access 토큰은 401이다")
    void accessTokenSignedWithAnotherKeyIsUnauthenticated() throws Exception {
        // given
        String forgedToken = createAccessTokenIssuedAgo(Duration.ZERO, ATTACKER_JWT_SECRET);

        // when
        ResultActions response =
                mockMvc.perform(get(MEMBER_ONLY_ENDPOINT).header(HttpHeaders.AUTHORIZATION, "Bearer " + forgedToken));

        // then
        response.andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("refresh 토큰으로는 API를 부를 수 없다")
    void refreshTokenIsNotAccessToken() throws Exception {
        // given
        String refreshToken = memberTokenService.issueTokens(MEMBER_ID).refreshToken();

        // when
        ResultActions response =
                mockMvc.perform(get(MEMBER_ONLY_ENDPOINT).header(HttpHeaders.AUTHORIZATION, "Bearer " + refreshToken));

        // then
        response.andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("access 토큰에 적힌 회원 번호를 바꾸면 401이다")
    void accessTokenWithChangedMemberIdIsUnauthenticated() throws Exception {
        // given: 7번 회원의 토큰에서 회원 번호만 8로 바꾸고 서명은 그대로 둔다
        String accessToken = memberTokenService.issueTokens(MEMBER_ID).accessToken();
        String[] tokenParts = accessToken.split("\\.");
        String header = tokenParts[0];
        String payload = new String(Base64.getUrlDecoder().decode(tokenParts[1]), StandardCharsets.UTF_8);
        String signature = tokenParts[2];

        String changedPayload = payload.replace("\"sub\":\"7\"", "\"sub\":\"8\"");
        assertThat(changedPayload).contains("\"sub\":\"8\"");

        String encodedPayload =
                Base64.getUrlEncoder().withoutPadding().encodeToString(changedPayload.getBytes(StandardCharsets.UTF_8));
        String changedToken = header + "." + encodedPayload + "." + signature;

        // when
        ResultActions response =
                mockMvc.perform(get(MEMBER_ONLY_ENDPOINT).header(HttpHeaders.AUTHORIZATION, "Bearer " + changedToken));

        // then
        response.andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ERR_UNAUTHENTICATED"));
    }

    private static String createAccessTokenIssuedAgo(Duration elapsed, String jwtSecret) {
        Clock issuedClock = Clock.fixed(Instant.now().minus(elapsed), ZoneOffset.UTC);
        return new AccessTokenService(issuedClock, jwtSecret).issueAccessToken(MEMBER_ID);
    }

    private static byte[] sha256(String token) throws Exception {
        return MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
    }
}
