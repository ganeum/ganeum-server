package com.ganeum.account.controller;

import static com.ganeum.global.jooq.Tables.ACCOUNT;
import static com.ganeum.global.jooq.Tables.DAILY_USAGE;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.account.MemberFixture;
import com.ganeum.account.service.AccessTokenService;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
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
                .andExpect(jsonPath("$.data.plan").value("FREE"))
                .andExpect(jsonPath("$.data.limits.ganeumiTurnsPerDay").value(20))
                .andExpect(jsonPath("$.data.limits.ganeumiTurnsLeft").value(20));
    }

    @Test
    @DisplayName("오늘 쓴 가느미 턴만 빼고, 어제 쓴 턴이나 판정 횟수는 빼지 않는다")
    void countsOnlyTurnsOfToday() throws Exception {
        // given
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Seoul"));
        saveUsage(MEMBER_ID, today, "GANEUMI_TURN", 2);
        saveUsage(MEMBER_ID, today, "PRICE_CHECK", 50);
        saveUsage(MEMBER_ID, today.minusDays(1), "GANEUMI_TURN", 20);
        saveUsage(OTHER_MEMBER_ID, today, "GANEUMI_TURN", 7);

        // when, then
        getMe(accessToken).andExpect(jsonPath("$.data.limits.ganeumiTurnsLeft").value(18));
        updateMe(accessToken, "{\"nickname\": \"알뜰한곰\"}")
                .andExpect(jsonPath("$.data.limits.ganeumiTurnsLeft").value(18));
    }

    @Test
    @DisplayName("프리미엄 회원의 한도는 하루 200턴이고, 다 쓰면 0으로 보인다")
    void premiumLimit() throws Exception {
        // given
        dslContext
                .update(ACCOUNT)
                .set(ACCOUNT.PLAN, "PREMIUM")
                .where(ACCOUNT.ID.eq(MEMBER_ID))
                .execute();
        saveUsage(MEMBER_ID, LocalDate.now(ZoneId.of("Asia/Seoul")), "GANEUMI_TURN", 201);

        // when, then
        getMe(accessToken)
                .andExpect(jsonPath("$.data.limits.ganeumiTurnsPerDay").value(200))
                .andExpect(jsonPath("$.data.limits.ganeumiTurnsLeft").value(0));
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

    @Test
    @DisplayName("닉네임만 보내면 닉네임만 바뀌고, 다른 회원은 그대로다")
    void updatesOnlyNickname() throws Exception {
        // given
        updateMe(accessToken, """
                {"defaults": {"region": "11", "channel": "ALL", "period": "1Y"}}
                """).andExpect(status().isOk());

        // when
        ResultActions response = updateMe(accessToken, """
                {"nickname": " 알뜰한곰 "}
                """);

        // then
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.nickname").value("알뜰한곰"));
        getMe(accessToken)
                .andExpect(jsonPath("$.data.nickname").value("알뜰한곰"))
                .andExpect(jsonPath("$.data.defaults.region").value("11"))
                .andExpect(jsonPath("$.data.defaults.channel").value("ALL"))
                .andExpect(jsonPath("$.data.defaults.period").value("1Y"));
        getMe(accessTokenService.issueAccessToken(OTHER_MEMBER_ID))
                .andExpect(jsonPath("$.data.nickname").value("장보는곰"));
    }

    @Test
    @DisplayName("비교 기간만 보내면 지역과 판매 채널, 닉네임은 그대로다")
    void updatesOnlySentDefault() throws Exception {
        // when
        ResultActions response = updateMe(accessToken, """
                {"nickname": null, "defaults": {"period": "6M"}}
                """);

        // then
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.nickname").value("장보는곰"))
                .andExpect(jsonPath("$.data.defaults.region").value("NATIONAL"))
                .andExpect(jsonPath("$.data.defaults.channel").value("OFFLINE"))
                .andExpect(jsonPath("$.data.defaults.period").value("6M"));
    }

    @RepeatedTest(5)
    @DisplayName("닉네임과 비교 기간을 동시에 따로 바꿔도 둘 다 반영된다")
    void simultaneousUpdatesDoNotOverwriteEachOther() throws Exception {
        // when
        sendAtTheSameTime(List.of(
                () -> updateMe(accessToken, "{\"nickname\": \"알뜰한곰\"}"),
                () -> updateMe(accessToken, "{\"defaults\": {\"period\": \"6M\"}}"),
                () -> updateMe(accessToken, "{\"defaults\": {\"region\": \"11\"}}")));

        // then
        getMe(accessToken)
                .andExpect(jsonPath("$.data.nickname").value("알뜰한곰"))
                .andExpect(jsonPath("$.data.defaults.period").value("6M"))
                .andExpect(jsonPath("$.data.defaults.region").value("11"));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            {"nickname": "곰"}                    | nickname
            {"nickname": "   "}                   | nickname
            {"defaults": {"region": "SEOUL"}}     | defaults.region
            {"defaults": {"channel": ""}}         | defaults.channel
            {"defaults": {"period": "30D"}}       | defaults.period
            """)
    @DisplayName("닉네임 길이나 비교 기본값이 맞지 않으면 400이다")
    void invalidInputIsValidationError(String requestBody, String invalidField) throws Exception {
        // when
        ResultActions response = updateMe(accessToken, requestBody);

        // then
        response.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ERR_VALIDATION"))
                .andExpect(jsonPath("$.errors[0].field").value(invalidField));
    }

    @Test
    @DisplayName("비회원은 내 정보를 수정할 수 없다")
    void guestCannotUpdate() throws Exception {
        // given
        String guestToken = issueGuestToken();

        // when
        ResultActions response = updateMe(guestToken, "{\"nickname\": \"비회원곰\"}");

        // then
        response.andExpect(status().isForbidden());
    }

    private void saveUsage(long accountId, LocalDate usageDate, String kind, int used) {
        dslContext
                .insertInto(DAILY_USAGE)
                .set(DAILY_USAGE.ACCOUNT_ID, accountId)
                .set(DAILY_USAGE.USAGE_DATE, usageDate)
                .set(DAILY_USAGE.KIND, kind)
                .set(DAILY_USAGE.USED, used)
                .execute();
    }

    private ResultActions updateMe(String token, String requestBody) throws Exception {
        return mockMvc.perform(patch(ME)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody));
    }

    private ResultActions getMe(String token) throws Exception {
        return mockMvc.perform(get(ME).header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }
}
