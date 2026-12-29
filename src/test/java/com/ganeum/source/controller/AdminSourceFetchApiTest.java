package com.ganeum.source.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.SourceApiStub.StubbedResponse;
import com.ganeum.account.MemberFixture;
import com.ganeum.account.service.AccessTokenService;
import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.entity.FetchStatus;
import com.ganeum.source.entity.SourceFetch;
import com.ganeum.source.repository.command.SourceFetchRepository;
import com.ganeum.source.service.CollectionService;
import com.ganeum.source.service.FetchParams;
import com.ganeum.source.service.SourceFetchService;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@DisplayName("수집 기록 API")
class AdminSourceFetchApiTest extends IntegrationTestSupport {

    static final String FETCHES = "/api/v1/admin/source-fetches";
    static final String SOURCES = "/api/v1/admin/price-sources";
    static final String KAMIS_PRICES = "/kamis/price";
    static final long MEMBER_ID = 7L;
    static final FetchParams KAMIS_PERIOD = FetchParams.ofDates(LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 28));
    static final String ONE_PRICE = """
            {"response": {"body": {"totalCount": 1, "items": {"item": [
              {"ctgry_cd":"100","exmn_dd_cnvs_prc":"3215","exmn_dd_prc":"64300","exmn_ymd":"20261224","grd_cd":"04",
               "grd_nm":"상품","item_cd":"111","item_nm":"쌀","mrkt_cd":"0110212","mrkt_nm":"경동","sgg_cd":"1101",
               "sgg_nm":"서울","unit":"kg","unit_sz":"20","vrty_cd":"01","vrty_nm":"20kg"}]}}}}
            """;

    @Autowired
    AccessTokenService accessTokenService;

    @Autowired
    CollectionService collectionService;

    @Autowired
    SourceFetchService sourceFetchService;

    @Autowired
    SourceFetchRepository sourceFetchRepository;

    @BeforeEach
    void setUpAdmin() {
        MemberFixture.save(dslContext, ADMIN_ID);
    }

    @Test
    @DisplayName("최신순으로 보여 주고, 무엇을 받았는지와 다시 수집할 수 있는지를 알려 준다")
    void listsLatestFirst() throws Exception {
        // given: 실패, 성공, 실패 순서로 수집했다
        failKamis();
        succeedKamis();
        failKamis();

        // when
        ResultActions response = send(get(FETCHES).param("source", "KAMIS_RETAIL"), ADMIN_ID);

        // then
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(3))
                .andExpect(jsonPath("$.data.items[0].label").value("12-15~12-28 조사분"))
                .andExpect(jsonPath("$.data.items[0].status").value("FAILED"))
                .andExpect(jsonPath("$.data.items[0].retryable").value(true))
                .andExpect(jsonPath("$.data.items[1].rowCount").value(1))
                .andExpect(jsonPath("$.data.items[1].error").isEmpty())
                .andExpect(jsonPath("$.data.items[2].retryable").value(false))
                .andExpect(jsonPath("$.data.nextCursor").isEmpty());
    }

    @Test
    @DisplayName("상태로 고르고, cursor로 더 오래된 기록을 이어서 읽는다")
    void filtersAndPages() throws Exception {
        // given
        failKamis();
        succeedKamis();
        failKamis();

        // when: 실패한 것만 하나씩 읽는다
        ResultActions firstPage = send(get(FETCHES).param("status", "FAILED").param("limit", "1"), ADMIN_ID);

        // then
        firstPage.andExpect(jsonPath("$.data.items.length()").value(1));
        String nextCursor =
                JsonPath.read(firstPage.andReturn().getResponse().getContentAsString(), "$.data.nextCursor");

        // when: 받은 cursor로 다음 페이지를 읽는다
        ResultActions secondPage =
                send(get(FETCHES).param("status", "FAILED").param("limit", "1").param("cursor", nextCursor), ADMIN_ID);

        // then
        secondPage
                .andExpect(jsonPath("$.data.items[0].status").value("FAILED"))
                .andExpect(jsonPath("$.data.items[0].retryable").value(false))
                .andExpect(jsonPath("$.data.nextCursor").isEmpty());
    }

    @Test
    @DisplayName("다시 수집하면 새 회차를 바로 돌려주고, 뒤에서 같은 기간을 받는다")
    void retriesInBackground() throws Exception {
        // given
        long failedId = failKamis();
        SOURCE_API.respond(KAMIS_PRICES, ONE_PRICE);

        // when
        ResultActions response = send(post(FETCHES + "/" + failedId + "/retry"), ADMIN_ID);

        // then
        response.andExpect(status().isAccepted())
                .andExpect(jsonPath("$.data.label").value("12-15~12-28 조사분"));
        Number newFetchId = JsonPath.read(response.andReturn().getResponse().getContentAsString(), "$.data.id");
        assertThat(newFetchId.longValue()).isNotEqualTo(failedId);
        SourceFetch retriedFetch = await().until(
                        () -> sourceFetchRepository
                                .findById(newFetchId.longValue())
                                .orElseThrow(),
                        sourceFetch -> sourceFetch.getStatus() != FetchStatus.RUNNING);
        assertThat(retriedFetch.getStatus()).isEqualTo(FetchStatus.SUCCEEDED);
        assertThat(retriedFetch.getRowCount()).isOne();
    }

    @Test
    @DisplayName("성공했거나 이미 다시 수집했거나 수집하는 중이면 409, 없는 기록이면 404다")
    void rejectsRetry() throws Exception {
        // given
        long retriedId = failKamis();
        long succeededId = succeedKamis();
        long runningId = sourceFetchService.start(FetchSource.KAMIS_RETAIL, KAMIS_PERIOD);

        // when, then
        for (long fetchId : new long[] {retriedId, succeededId, runningId}) {
            send(post(FETCHES + "/" + fetchId + "/retry"), ADMIN_ID)
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("ERR_CONFLICT"));
        }
        send(post(FETCHES + "/999999/retry"), ADMIN_ID).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("판정과 추이에 쓰는 출처 네 개의 최근 조사일과 마지막 수집을 보여 준다")
    void summarizesSources() throws Exception {
        // given
        succeedKamis();
        failKamis();

        // when
        ResultActions response = send(get(SOURCES), ADMIN_ID);

        // then
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(4))
                .andExpect(jsonPath("$.data.items[0].source").value("KAMIS_RETAIL"))
                .andExpect(jsonPath("$.data.items[0].latestDate").value("2026-12-24"))
                .andExpect(jsonPath("$.data.items[0].lastFetch.status").value("FAILED"))
                .andExpect(jsonPath("$.data.items[1].latestDate").isEmpty())
                .andExpect(jsonPath("$.data.items[1].lastFetch").isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {FETCHES, SOURCES})
    @DisplayName("관리자가 아닌 회원은 403이다")
    void memberIsForbidden(String path) throws Exception {
        // given
        MemberFixture.save(dslContext, MEMBER_ID);

        // when
        ResultActions response = send(get(path), MEMBER_ID);

        // then
        response.andExpect(status().isForbidden());
    }

    private long failKamis() {
        SOURCE_API.respond(KAMIS_PRICES, query -> new StubbedResponse(500, ""));
        return collectionService.collect(FetchSource.KAMIS_RETAIL, KAMIS_PERIOD);
    }

    private long succeedKamis() {
        SOURCE_API.respond(KAMIS_PRICES, ONE_PRICE);
        return collectionService.collect(FetchSource.KAMIS_RETAIL, KAMIS_PERIOD);
    }

    private ResultActions send(MockHttpServletRequestBuilder request, long accountId) throws Exception {
        return mockMvc.perform(
                request.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessTokenService.issueAccessToken(accountId)));
    }
}
