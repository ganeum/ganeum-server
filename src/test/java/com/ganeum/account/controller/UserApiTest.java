package com.ganeum.account.controller;

import static com.ganeum.global.jooq.Tables.ACCOUNT;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.account.MemberFixture;
import com.ganeum.account.service.AccessTokenService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

class UserApiTest extends IntegrationTestSupport {

    static final String ME = "/api/v1/users/me";
    static final long MEMBER_ID = 7L;
    static final long OTHER_MEMBER_ID = 8L;

    @Autowired
    AccessTokenService accessTokenService;

    String accessToken;

    @BeforeEach
    void setUpMembers() {
        MemberFixture.save(dslContext, MEMBER_ID);
        MemberFixture.save(dslContext, OTHER_MEMBER_ID);
        accessToken = accessTokenService.issueAccessToken(MEMBER_ID);
    }

    @Test
    @DisplayName("회원은 자기 정보를 받고, createdAt은 계정을 만든 시각이 아니라 가입한 시각이다")
    void returnsMyInfo() throws Exception {
        // when
        ResultActions response = getMe(accessToken);

        // then
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(MEMBER_ID))
                .andExpect(jsonPath("$.data.nickname").value("장보는곰"))
                .andExpect(jsonPath("$.data.provider").value("KAKAO"))
                .andExpect(jsonPath("$.data.email").value("bear@kakao.com"))
                .andExpect(jsonPath("$.data.defaults.region").value("NATIONAL"))
                .andExpect(jsonPath("$.data.defaults.channel").value("OFFLINE"))
                .andExpect(jsonPath("$.data.defaults.period").value("3M"))
                .andExpect(jsonPath("$.data.createdAt").value("2026-11-24T10:20:00+09:00"))
                .andExpect(jsonPath("$.data.plan").value("FREE"));
    }

    @Test
    @DisplayName("비회원 토큰이면 403이다")
    void guestIsForbidden() throws Exception {
        // given
        String guestToken = issueGuestToken();

        // when
        ResultActions response = getMe(guestToken);

        // then
        response.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ERR_FORBIDDEN"));
    }

    @Test
    @DisplayName("access 토큰이 유효해도 계정이 지워졌으면 401이다")
    void deletedAccountIsUnauthenticated() throws Exception {
        // given
        dslContext.deleteFrom(ACCOUNT).where(ACCOUNT.ID.eq(MEMBER_ID)).execute();

        // when
        ResultActions response = getMe(accessToken);

        // then
        response.andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ERR_UNAUTHENTICATED"));
    }

    private ResultActions getMe(String token) throws Exception {
        return mockMvc.perform(get(ME).header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }
}
