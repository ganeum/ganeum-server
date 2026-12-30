package com.ganeum.source.controller;

import static com.ganeum.catalog.ReferenceFixture.saveItemPrice;
import static com.ganeum.catalog.ReferenceFixture.saveItemRange;
import static com.ganeum.catalog.ReferenceFixture.saveTrendPoint;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.catalog.ProductSource;
import com.ganeum.source.SourcePriceFixture;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

@DisplayName("출처 안내 API")
class SourceGuideApiTest extends IntegrationTestSupport {

    static final long ZUCCHINI = 11L;
    static final long RAMEN = 115L;

    @Test
    @DisplayName("출처마다 안내 문구와 기준가로 쓰는 최근 조사일을 주고, 조사일이 오래됐거나 자료가 없으면 지연으로 표시한다")
    void listsSourcesWithLatestDates() throws Exception {
        // given: 참가격의 새 조사일은 받았지만 매장이 덜 모여서 아직 기준가로 쓰지 않는다
        LocalDate today = LocalDate.now(ZoneId.of("Asia/Seoul"));
        saveItemPrice(dslContext, ZUCCHINI, today.minusDays(8), "1980");
        saveItemRange(dslContext, RAMEN, ProductSource.CHAMGAGYEOK, today.minusDays(40), "616", "1160");
        SourcePriceFixture.saveStorePrices(dslContext, 1L, today.minusDays(12), 1L, 3080);
        saveTrendPoint(dslContext, RAMEN, "KOSIS", today.minusDays(60), "102.25");

        // when
        ResultActions response = mockMvc.perform(
                get("/api/v1/sources").header(HttpHeaders.AUTHORIZATION, "Bearer " + issueGuestToken()));

        // then
        response.andExpect(status().isOk())
                .andExpect(
                        jsonPath("$.data.items[*].source").value(contains("KAMIS", "CHAMGAGYEOK", "ONLINE", "KOSIS")))
                .andExpect(jsonPath("$.data.items[*].delayed").value(contains(true, false, true, false)))
                .andExpect(jsonPath("$.data.items[0].latestDate")
                        .value(today.minusDays(8).toString()))
                .andExpect(jsonPath("$.data.items[1].name").value("참가격 매장 가격"))
                .andExpect(jsonPath("$.data.items[1].provider").value("한국소비자원"))
                .andExpect(jsonPath("$.data.items[1].use").value("가공식품, 음료, 과자, 생활용품 판정"))
                .andExpect(jsonPath("$.data.items[1].refresh").value("2~6주마다"))
                .andExpect(jsonPath("$.data.items[1].attribution").value("출처: 한국소비자원 참가격"))
                .andExpect(jsonPath("$.data.items[1].latestDate")
                        .value(today.minusDays(40).toString()))
                .andExpect(jsonPath("$.data.items[2].latestDate").isEmpty())
                .andExpect(jsonPath("$.data.items[3].latestDate")
                        .value(today.minusDays(60).toString()));
    }
}
