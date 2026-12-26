package com.ganeum.account.security;

import static com.ganeum.global.jooq.Tables.ACCOUNT;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.account.MemberFixture;
import com.ganeum.account.service.AccessTokenService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

class AdminAccessTest extends IntegrationTestSupport {

    // 컨트롤러가 없는 경로다. 인증과 권한을 통과하면 404가 온다.
    static final String ADMIN_ONLY_ENDPOINT = "/api/v1/admin/no-such-api";
    static final long MEMBER_ID = 7L;

    @Autowired
    AccessTokenService accessTokenService;

    @Test
    @DisplayName("설정에 적은 회원은 관리자 경로와 회원 전용 경로를 모두 부를 수 있다")
    void adminPassesAdminAndMemberPaths() throws Exception {
        // given
        MemberFixture.save(dslContext, ADMIN_ID);
        String adminToken = accessTokenService.issueAccessToken(ADMIN_ID);

        // when
        ResultActions adminResponse = send(adminToken, ADMIN_ONLY_ENDPOINT);
        ResultActions memberResponse = send(adminToken, "/api/v1/users/me");

        // then
        adminResponse.andExpect(status().isNotFound());
        memberResponse.andExpect(status().isOk());
    }

    @Test
    @DisplayName("관리자가 아닌 회원은 403이다")
    void memberIsForbidden() throws Exception {
        // given
        String memberToken = accessTokenService.issueAccessToken(MEMBER_ID);

        // when
        ResultActions response = send(memberToken, ADMIN_ONLY_ENDPOINT);

        // then
        response.andExpect(status().isForbidden()).andExpect(jsonPath("$.code").value("ERR_FORBIDDEN"));
    }

    @Test
    @DisplayName("계정 번호가 관리자와 같아도 비회원 토큰이면 403이다")
    void guestWithAdminIdIsForbidden() throws Exception {
        // given
        String guestToken = issueGuestToken();
        dslContext.update(ACCOUNT).set(ACCOUNT.ID, ADMIN_ID).execute();

        // when
        ResultActions response = send(guestToken, ADMIN_ONLY_ENDPOINT);

        // then
        response.andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("토큰이 없으면 401이다")
    void requestWithoutTokenIsUnauthenticated() throws Exception {
        // when
        ResultActions response = mockMvc.perform(get(ADMIN_ONLY_ENDPOINT));

        // then
        response.andExpect(status().isUnauthorized());
    }

    private ResultActions send(String token, String path) throws Exception {
        return mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }
}
