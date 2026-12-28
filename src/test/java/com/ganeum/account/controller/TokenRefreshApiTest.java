package com.ganeum.account.controller;

import static com.ganeum.global.jooq.Tables.REFRESH_TOKEN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.account.dto.MemberTokens;
import com.ganeum.account.entity.RefreshToken;
import com.ganeum.account.repository.command.RefreshTokenRepository;
import com.ganeum.account.service.MemberTokenService;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.ResultActions;

class TokenRefreshApiTest extends IntegrationTestSupport {

    static final Long MEMBER_ID = 7L;

    @Autowired
    MemberTokenService memberTokenService;

    @Autowired
    RefreshTokenRepository refreshTokenRepository;

    @Test
    @DisplayName("refresh 토큰을 보내면 같은 묶음의 새 토큰 두 개를 받는다")
    void issuesNewTokensInSameFamily() throws Exception {
        // given
        MemberTokens issuedTokens = memberTokenService.issueTokens(MEMBER_ID);

        // when
        ResultActions response = refresh(issuedTokens.refreshToken());

        // then
        response.andExpect(status().isOk());
        String newRefreshToken = read(response, "$.data.refreshToken");
        String newAccessToken = read(response, "$.data.accessToken");
        assertThat(newRefreshToken).startsWith("rt_").isNotEqualTo(issuedTokens.refreshToken());
        mockMvc.perform(get("/api/v1/bookmarks/items").header(HttpHeaders.AUTHORIZATION, "Bearer " + newAccessToken))
                .andExpect(status().isOk());

        List<RefreshToken> savedTokens = refreshTokenRepository.findAll();
        assertThat(savedTokens).hasSize(2);
        assertThat(savedTokens.getFirst().isUsed()).isTrue();
        assertThat(savedTokens.getLast().isUsed()).isFalse();
        assertThat(savedTokens.getLast().getFamilyId())
                .isEqualTo(savedTokens.getFirst().getFamilyId());
        assertThat(savedTokens.getLast().getAccountId()).isEqualTo(MEMBER_ID);
    }

    @Test
    @DisplayName("이미 쓴 refresh 토큰을 다시 보내면 401이고, 그 토큰으로 받은 새 토큰도 함께 폐기된다")
    void reusedTokenRevokesWholeFamily() throws Exception {
        // given
        String oldRefreshToken = memberTokenService.issueTokens(MEMBER_ID).refreshToken();
        String newRefreshToken = read(refresh(oldRefreshToken), "$.data.refreshToken");

        // when: 이미 쓴 토큰을 다시 보낸다
        ResultActions reusedResponse = refresh(oldRefreshToken);

        // then
        reusedResponse
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ERR_UNAUTHENTICATED"));

        // when: 아직 쓰지 않은 새 토큰을 보낸다
        ResultActions newTokenResponse = refresh(newRefreshToken);

        // then
        newTokenResponse.andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("한 기기의 토큰이 폐기되어도 따로 로그인한 다른 기기의 토큰은 쓸 수 있다")
    void otherLoginsAreNotRevoked() throws Exception {
        // given
        String leakedToken = memberTokenService.issueTokens(MEMBER_ID).refreshToken();
        String otherDeviceToken = memberTokenService.issueTokens(MEMBER_ID).refreshToken();
        refresh(leakedToken).andExpect(status().isOk());
        refresh(leakedToken).andExpect(status().isUnauthorized());

        // when
        ResultActions response = refresh(otherDeviceToken);

        // then
        response.andExpect(status().isOk());
    }

    @Test
    @DisplayName("같은 refresh 토큰을 동시에 여러 번 보내면 하나만 성공하고, 유출로 보아 묶음을 폐기한다")
    void simultaneousRefreshSucceedsOnce() throws Exception {
        // given
        String refreshToken = memberTokenService.issueTokens(MEMBER_ID).refreshToken();

        // when
        List<MockHttpServletResponse> responses = sendAtTheSameTime(5, () -> refresh(refreshToken));

        // then
        assertThat(responses)
                .extracting(MockHttpServletResponse::getStatus)
                .containsExactlyInAnyOrder(200, 401, 401, 401, 401);
        assertThat(refreshTokenRepository.findAll()).hasSize(2).allMatch(RefreshToken::isRevoked);
    }

    @Test
    @DisplayName("만료된 refresh 토큰은 401이다")
    void expiredTokenIsUnauthenticated() throws Exception {
        // given
        String refreshToken = memberTokenService.issueTokens(MEMBER_ID).refreshToken();
        dslContext
                .update(REFRESH_TOKEN)
                .set(REFRESH_TOKEN.EXPIRES_AT, LocalDateTime.now(ZoneOffset.UTC).minusSeconds(1))
                .execute();

        // when
        ResultActions response = refresh(refreshToken);

        // then
        response.andExpect(status().isUnauthorized());
        assertThat(refreshTokenRepository.count()).isOne();
    }

    @Test
    @DisplayName("서버가 발급하지 않은 refresh 토큰은 401이다")
    void unknownTokenIsUnauthenticated() throws Exception {
        // when
        ResultActions response = refresh("rt_nobody");

        // then
        response.andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ERR_UNAUTHENTICATED"));
    }

    @Test
    @DisplayName("refreshToken을 보내지 않으면 400이다")
    void missingTokenIsValidationError() throws Exception {
        // when
        ResultActions response = sendRefresh("{}");

        // then
        response.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("refreshToken"));
    }

    private ResultActions refresh(String refreshToken) throws Exception {
        return sendRefresh("""
                {"refreshToken": "%s"}
                """.formatted(refreshToken));
    }

    private ResultActions sendRefresh(String requestBody) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody));
    }

    private static String read(ResultActions response, String path) throws Exception {
        return JsonPath.read(response.andReturn().getResponse().getContentAsString(), path);
    }
}
