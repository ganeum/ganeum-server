package com.ganeum.pricecheck.controller;

import static com.ganeum.catalog.ReferenceFixture.saveItemPrice;
import static com.ganeum.global.jooq.Tables.DAILY_USAGE;
import static com.ganeum.global.jooq.Tables.IDEMPOTENCY_KEY;
import static com.ganeum.global.jooq.Tables.PRICE_CHECK;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.ResultActions;

@DisplayName("판정의 중복 요청과 하루 한도")
class PriceCheckLimitApiTest extends PriceCheckApiTestSupport {

    static final String KEY = "8f1c2f6e-0d0c-4f7e-9a53-6a4f9a1f0b11";
    static final int CHECKS_PER_DAY = 100;

    @BeforeEach
    void saveCabbagePrice() {
        saveItemPrice(dslContext, CABBAGE, today.minusDays(1), "4000");
    }

    @Test
    @DisplayName("같은 키로 다시 보내면 409이고, 판정도 횟수도 늘지 않는다")
    void sameKeyIsRejected() throws Exception {
        // given
        check(memberToken, KEY, cabbageCheck(3400)).andExpect(status().isOk());

        // when
        ResultActions response = check(memberToken, KEY, cabbageCheck(3400));

        // then
        response.andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ERR_IDEMPOTENCY_KEY_REUSED"));
        assertThat(dslContext.fetchCount(PRICE_CHECK)).isEqualTo(1);
        assertThat(usedToday()).isEqualTo(1);
    }

    @Test
    @DisplayName("하루의 마지막 판정을 같은 키로 다시 보내면, 한도를 다 썼어도 409다")
    void sameKeyAfterLastCheckOfDay() throws Exception {
        // given
        saveUsage(today, CHECKS_PER_DAY - 1);
        check(memberToken, KEY, cabbageCheck(3400)).andExpect(status().isOk());

        // when
        ResultActions response = check(memberToken, KEY, cabbageCheck(3400));

        // then
        response.andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("ERR_IDEMPOTENCY_KEY_REUSED"));
        assertThat(usedToday()).isEqualTo(CHECKS_PER_DAY);
    }

    @RepeatedTest(5)
    @DisplayName("한도를 다 쓴 뒤 같은 새 키로 동시에 보내도, 서버 오류 없이 모두 429다")
    void simultaneousSameKeyOverLimit() throws Exception {
        // given
        saveUsage(today, CHECKS_PER_DAY);

        // when
        List<MockHttpServletResponse> responses =
                sendAtTheSameTime(5, () -> check(memberToken, KEY, cabbageCheck(3400)));

        // then
        assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsOnly(429);
        assertThat(usedToday()).isEqualTo(CHECKS_PER_DAY);
    }

    @Test
    @DisplayName("다른 계정은 같은 키를 쓸 수 있다")
    void otherAccountMayUseSameKey() throws Exception {
        // given
        check(memberToken, KEY, cabbageCheck(3400)).andExpect(status().isOk());

        // when, then
        check(accessTokenService.issueAccessToken(OTHER_MEMBER_ID), KEY, cabbageCheck(3400))
                .andExpect(status().isOk());
    }

    @RepeatedTest(3)
    @DisplayName("같은 키로 동시에 보내면 하나만 판정한다")
    void simultaneousSameKey() throws Exception {
        // when
        List<MockHttpServletResponse> responses =
                sendAtTheSameTime(5, () -> check(memberToken, KEY, cabbageCheck(3400)));

        // then
        assertThat(responses)
                .extracting(MockHttpServletResponse::getStatus)
                .containsExactlyInAnyOrder(200, 409, 409, 409, 409);
        assertThat(usedToday()).isEqualTo(1);
    }

    @RepeatedTest(5)
    @DisplayName("어제 쓴 키를 동시에 다시 보내면, 서버 오류 없이 모두 409를 받고 횟수도 세지 않는다")
    void simultaneousRejectionsDoNotDeadlock() throws Exception {
        // given: 오늘 첫 요청이라 사용량 행이 아직 없다
        dslContext
                .insertInto(IDEMPOTENCY_KEY)
                .set(IDEMPOTENCY_KEY.ACCOUNT_ID, MEMBER_ID)
                .set(IDEMPOTENCY_KEY.IDEM_KEY, KEY)
                .set(IDEMPOTENCY_KEY.ENDPOINT, "CHECK-01")
                .set(IDEMPOTENCY_KEY.CREATED_AT, today.minusDays(1).atStartOfDay())
                .execute();

        // when
        List<MockHttpServletResponse> responses =
                sendAtTheSameTime(5, () -> check(memberToken, KEY, cabbageCheck(3400)));

        // then
        assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsOnly(409);
        assertThat(dslContext.fetchCount(DAILY_USAGE)).isZero();
    }

    @Test
    @DisplayName("규격이 잘못된 요청은 키를 쓰거나 횟수를 세지 않아서, 고친 뒤 같은 키로 다시 보낼 수 있다")
    void invalidRequestReleasesKey() throws Exception {
        // when, then: 배추는 무게로 비교할 수 없다
        check(memberToken, KEY, """
                {"itemId": %d, "size": {"amount": 1, "unit": "KG"}, "price": 3000}
                """.formatted(CABBAGE)).andExpect(status().isBadRequest());
        assertThat(dslContext.fetchCount(IDEMPOTENCY_KEY)).isZero();
        assertThat(dslContext.fetchCount(DAILY_USAGE)).isZero();

        // when, then
        check(memberToken, KEY, cabbageCheck(3400)).andExpect(status().isOk());
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "한글키", "has space"})
    @DisplayName("키가 비었거나 저장할 수 없는 문자가 있으면 400이다")
    void invalidKey(String key) throws Exception {
        // when, then
        check(memberToken, key, cabbageCheck(3400))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ERR_VALIDATION"));
    }

    @Test
    @DisplayName("키를 보내지 않거나 100자를 넘으면 400이다")
    void missingOrTooLongKey() throws Exception {
        // when, then
        send(
                        memberToken,
                        post(PRICE_CHECKS)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(cabbageCheck(3400)))
                .andExpect(status().isBadRequest());
        check(memberToken, "k".repeat(101), cabbageCheck(3400)).andExpect(status().isBadRequest());
        check(memberToken, "k".repeat(100), cabbageCheck(3400)).andExpect(status().isOk());
    }

    @Test
    @DisplayName("하루 100번째까지는 남은 횟수를 알려 주고, 넘으면 자정까지 남은 초와 함께 429를 준다")
    void limitsChecksPerDay() throws Exception {
        // given
        saveUsage(today, CHECKS_PER_DAY - 2);
        saveUsage(today.minusDays(1), CHECKS_PER_DAY);

        // when, then
        check(memberToken, cabbageCheck(3400)).andExpect(header().string("X-RateLimit-Remaining", "1"));
        check(memberToken, cabbageCheck(3400)).andExpect(header().string("X-RateLimit-Remaining", "0"));

        // when
        ResultActions response = check(memberToken, KEY, cabbageCheck(3400));

        // then
        response.andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("ERR_RATE_LIMITED"));
        long secondsToMidnight = Duration.between(
                        Instant.now(), today.plusDays(1).atStartOfDay(ZoneId.of("Asia/Seoul")))
                .toSeconds();
        assertThat(Long.parseLong(response.andReturn().getResponse().getHeader(HttpHeaders.RETRY_AFTER)))
                .isBetween(secondsToMidnight, secondsToMidnight + 5);
        assertThat(usedToday()).isEqualTo(CHECKS_PER_DAY);
        assertThat(dslContext.fetchCount(IDEMPOTENCY_KEY, IDEMPOTENCY_KEY.IDEM_KEY.eq(KEY)))
                .isZero();
    }

    @Test
    @DisplayName("동시에 보낸 판정을 빠뜨리지 않고 세고, 한도를 넘긴 요청만 막는다")
    void countsSimultaneousChecks() throws Exception {
        // given
        saveUsage(today, CHECKS_PER_DAY - 3);

        // when
        List<MockHttpServletResponse> responses = sendAtTheSameTime(8, () -> check(memberToken, cabbageCheck(3400)));

        // then
        assertThat(responses)
                .extracting(MockHttpServletResponse::getStatus)
                .containsExactlyInAnyOrder(200, 200, 200, 429, 429, 429, 429, 429);
        assertThat(usedToday()).isEqualTo(CHECKS_PER_DAY);
    }

    private int usedToday() {
        return dslContext
                .select(DAILY_USAGE.USED)
                .from(DAILY_USAGE)
                .where(DAILY_USAGE.ACCOUNT_ID.eq(MEMBER_ID), DAILY_USAGE.USAGE_DATE.eq(today))
                .fetchSingle(DAILY_USAGE.USED);
    }

    private void saveUsage(LocalDate usageDate, int used) {
        dslContext
                .insertInto(DAILY_USAGE)
                .set(DAILY_USAGE.ACCOUNT_ID, MEMBER_ID)
                .set(DAILY_USAGE.USAGE_DATE, usageDate)
                .set(DAILY_USAGE.KIND, "PRICE_CHECK")
                .set(DAILY_USAGE.USED, used)
                .execute();
    }
}
