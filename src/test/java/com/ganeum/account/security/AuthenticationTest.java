package com.ganeum.account.security;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.IntegrationTestSupport;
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
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;

// 아직 없는 경로로 본다. 인증을 통과하면 404, 막히면 401이나 403이 온다.
class AuthenticationTest extends IntegrationTestSupport {

    static final String PROTECTED = "/api/v1/price-checks";
    static final String MEMBER_ONLY = "/api/v1/users/me";
    static final Long MEMBER_ID = 7L;

    @Autowired
    AccountRepository accountRepository;

    @Autowired
    MemberTokenService memberTokenService;

    @Test
    void requestWithoutTokenIsUnauthenticated() throws Exception {
        mockMvc.perform(get(PROTECTED))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("ERR_UNAUTHENTICATED"))
                .andExpect(jsonPath("$.instance").value(PROTECTED));
    }

    @Test
    void guestTokenPassesAuthentication() throws Exception {
        mockMvc.perform(get(PROTECTED).header(HttpHeaders.AUTHORIZATION, "Bearer " + issueGuestToken()))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ERR_NOT_FOUND"));
    }

    @Test
    void expiredGuestTokenIsUnauthenticated() throws Exception {
        String token = "gst_expired-token";
        accountRepository.save(Account.createGuest(
                sha256(token), UUID.randomUUID(), Instant.now().minusSeconds(1)));

        mockMvc.perform(get(PROTECTED).header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ERR_UNAUTHENTICATED"));
    }

    @Test
    void unknownTokenIsUnauthenticated() throws Exception {
        mockMvc.perform(get(PROTECTED).header(HttpHeaders.AUTHORIZATION, "Bearer gst_nobody"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void guestCannotCallMemberOnlyApi() throws Exception {
        mockMvc.perform(get(MEMBER_ONLY).header(HttpHeaders.AUTHORIZATION, "Bearer " + issueGuestToken()))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("ERR_FORBIDDEN"));
    }

    @Test
    @DisplayName("회원의 access 토큰으로 회원 전용 경로를 부를 수 있다")
    void memberAccessTokenPassesMemberOnlyPath() throws Exception {
        String accessToken = memberTokenService.issueTokens(MEMBER_ID).accessToken();

        mockMvc.perform(get(MEMBER_ONLY).header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ERR_NOT_FOUND"));
    }

    @Test
    @DisplayName("access 토큰은 발급한 지 1시간이 되기 전까지 쓸 수 있고, 지나면 401이다")
    void accessTokenExpiresAfterOneHour() throws Exception {
        String issued59MinutesAgo = accessTokenIssuedBefore(Duration.ofMinutes(59), JWT_SECRET);
        String issuedOverOneHourAgo =
                accessTokenIssuedBefore(Duration.ofMinutes(60).plusSeconds(1), JWT_SECRET);

        mockMvc.perform(get(MEMBER_ONLY).header(HttpHeaders.AUTHORIZATION, "Bearer " + issued59MinutesAgo))
                .andExpect(status().isNotFound());
        mockMvc.perform(get(MEMBER_ONLY).header(HttpHeaders.AUTHORIZATION, "Bearer " + issuedOverOneHourAgo))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ERR_UNAUTHENTICATED"));
    }

    @Test
    @DisplayName("다른 키로 서명한 access 토큰은 401이다")
    void accessTokenSignedWithAnotherKeyIsUnauthenticated() throws Exception {
        String forgedToken = accessTokenIssuedBefore(Duration.ZERO, "attacker-jwt-secret-that-is-32-bytes-long");

        mockMvc.perform(get(MEMBER_ONLY).header(HttpHeaders.AUTHORIZATION, "Bearer " + forgedToken))
                .andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("refresh 토큰으로는 API를 부를 수 없다")
    void refreshTokenIsNotAccessToken() throws Exception {
        String refreshToken = memberTokenService.issueTokens(MEMBER_ID).refreshToken();

        mockMvc.perform(get(MEMBER_ONLY).header(HttpHeaders.AUTHORIZATION, "Bearer " + refreshToken))
                .andExpect(status().isUnauthorized());
    }

    private static String accessTokenIssuedBefore(Duration elapsed, String jwtSecret) {
        Clock issuedClock = Clock.fixed(Instant.now().minus(elapsed), ZoneOffset.UTC);
        return new AccessTokenService(issuedClock, jwtSecret).issueAccessToken(MEMBER_ID);
    }

    private static byte[] sha256(String token) throws Exception {
        return MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
    }
}
