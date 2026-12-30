package com.ganeum.pricecheck.controller;

import static com.ganeum.source.SourcePriceFixture.saveStores;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.IntegrationTestSupport;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

@DisplayName("비교 조건 목록 API")
class CompareOptionApiTest extends IntegrationTestSupport {

    @Test
    @DisplayName("지역은 전국 평균과 참가격이 조사하는 매장이 있는 시도만 준다")
    void listsRegionsWithStores() throws Exception {
        // given: 시도를 알 수 없는 매장도 있다
        saveStores(dslContext, 1L, 2, "26");
        saveStores(dslContext, 3L, 1, "11");
        saveStores(dslContext, 4L, 1, "12");
        saveStores(dslContext, 5L, 1, null);

        // when
        ResultActions response = mockMvc.perform(
                get("/api/v1/compare-options").header(HttpHeaders.AUTHORIZATION, "Bearer " + issueGuestToken()));

        // then
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.regions[*].code").value(contains("NATIONAL", "11", "12", "26")))
                .andExpect(jsonPath("$.data.regions[*].name").value(contains("전국 평균", "서울", "전남광주", "부산")))
                .andExpect(jsonPath("$.data.channels[*].code").value(contains("OFFLINE", "ONLINE", "ALL")))
                .andExpect(jsonPath("$.data.periods[*].code").value(contains("1M", "3M", "6M", "1Y")))
                .andExpect(jsonPath("$.data.periods[1].name").value("최근 3개월"))
                .andExpect(jsonPath("$.data.defaults.region").value("NATIONAL"))
                .andExpect(jsonPath("$.data.defaults.channel").value("OFFLINE"))
                .andExpect(jsonPath("$.data.defaults.period").value("3M"));
    }

    @Test
    @DisplayName("토큰이 없으면 401이다")
    void requiresToken() throws Exception {
        // when, then
        mockMvc.perform(get("/api/v1/compare-options")).andExpect(status().isUnauthorized());
    }
}
