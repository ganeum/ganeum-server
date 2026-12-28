package com.ganeum.account.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.account.dto.MemberTokens;
import com.ganeum.account.service.MemberTokenService;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.ResultActions;

class LogoutApiTest extends IntegrationTestSupport {

    static final Long MEMBER_ID = 7L;
    static final Long OTHER_MEMBER_ID = 8L;

    @Autowired
    MemberTokenService memberTokenService;

    @Test
    @DisplayName("로그아웃하면 204이고, 그 refresh 토큰으로는 갱신할 수 없다")
    void revokesRefreshToken() throws Exception {
        // given
        MemberTokens tokens = memberTokenService.issueTokens(MEMBER_ID);

        // when
        ResultActions response = logout(tokens.accessToken(), tokens.refreshToken());

        // then
        response.andExpect(status().isNoContent()).andExpect(content().string(""));
        refresh(tokens.refreshToken()).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("갱신하면서 바뀐 옛 refresh 토큰으로 로그아웃해도 새 토큰까지 폐기된다")
    void oldTokenRevokesRenewedToken() throws Exception {
        // given
        MemberTokens oldTokens = memberTokenService.issueTokens(MEMBER_ID);
        MemberTokens newTokens = memberTokenService.refreshTokens(oldTokens.refreshToken());

        // when
        ResultActions response = logout(newTokens.accessToken(), oldTokens.refreshToken());

        // then
        response.andExpect(status().isNoContent());
        refresh(newTokens.refreshToken()).andExpect(status().isUnauthorized());
    }

    @RepeatedTest(5)
    @DisplayName("같은 묶음의 토큰들로 동시에 로그아웃해도 모두 204이고 묶음이 폐기된다")
    void simultaneousLogoutsRevokeFamily() throws Exception {
        // given
        MemberTokens firstTokens = memberTokenService.issueTokens(MEMBER_ID);
        MemberTokens secondTokens = memberTokenService.refreshTokens(firstTokens.refreshToken());
        MemberTokens lastTokens = memberTokenService.refreshTokens(secondTokens.refreshToken());

        // when
        List<MockHttpServletResponse> responses = sendAtTheSameTime(List.of(
                () -> logout(lastTokens.accessToken(), firstTokens.refreshToken()),
                () -> logout(lastTokens.accessToken(), secondTokens.refreshToken()),
                () -> logout(lastTokens.accessToken(), lastTokens.refreshToken())));

        // then
        assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsOnly(204);
        refresh(lastTokens.refreshToken()).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("다른 회원의 refresh 토큰을 보내면 아무것도 폐기하지 않는다")
    void otherMembersTokenIsNotRevoked() throws Exception {
        // given
        MemberTokens myTokens = memberTokenService.issueTokens(MEMBER_ID);
        MemberTokens otherMembersTokens = memberTokenService.issueTokens(OTHER_MEMBER_ID);

        // when
        ResultActions response = logout(myTokens.accessToken(), otherMembersTokens.refreshToken());

        // then
        response.andExpect(status().isNoContent());
        refresh(otherMembersTokens.refreshToken()).andExpect(status().isOk());
    }

    @Test
    @DisplayName("한 기기에서 로그아웃해도 다른 기기의 로그인은 유지된다")
    void otherDeviceStaysSignedIn() throws Exception {
        // given
        MemberTokens phoneTokens = memberTokenService.issueTokens(MEMBER_ID);
        MemberTokens tabletTokens = memberTokenService.issueTokens(MEMBER_ID);

        // when
        logout(phoneTokens.accessToken(), phoneTokens.refreshToken()).andExpect(status().isNoContent());

        // then
        refresh(tabletTokens.refreshToken()).andExpect(status().isOk());
    }

    @Test
    @DisplayName("이미 로그아웃한 토큰으로 다시 로그아웃해도 204다")
    void repeatedLogoutIsNoContent() throws Exception {
        // given
        MemberTokens tokens = memberTokenService.issueTokens(MEMBER_ID);
        logout(tokens.accessToken(), tokens.refreshToken()).andExpect(status().isNoContent());

        // when
        ResultActions response = logout(tokens.accessToken(), tokens.refreshToken());

        // then
        response.andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("토큰이 없으면 401이고, 비회원 토큰이면 403이다")
    void onlyMembersCanLogOut() throws Exception {
        // given
        String guestToken = issueGuestToken();

        // when
        ResultActions responseWithoutToken = mockMvc.perform(post("/api/v1/auth/logout")
                .contentType(MediaType.APPLICATION_JSON)
                .content(tokenBody("rt_any")));
        ResultActions guestResponse = logout(guestToken, "rt_any");

        // then
        responseWithoutToken
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ERR_UNAUTHENTICATED"));
        guestResponse
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ERR_FORBIDDEN"));
    }

    private ResultActions logout(String accessToken, String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/logout")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(tokenBody(refreshToken)));
    }

    private ResultActions refresh(String refreshToken) throws Exception {
        return mockMvc.perform(post("/api/v1/auth/refresh")
                .contentType(MediaType.APPLICATION_JSON)
                .content(tokenBody(refreshToken)));
    }

    private static String tokenBody(String refreshToken) {
        return """
                {"refreshToken": "%s"}
                """.formatted(refreshToken);
    }
}
