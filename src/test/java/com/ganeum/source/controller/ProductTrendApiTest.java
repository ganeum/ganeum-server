package com.ganeum.source.controller;

import static com.ganeum.catalog.ReferenceFixture.saveOnlineReference;
import static com.ganeum.catalog.ReferenceFixture.saveStoreReference;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.catalog.CatalogFixture;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

@DisplayName("상품 가격 추이 API")
class ProductTrendApiTest extends IntegrationTestSupport {

    static final long SHIN_RAMEN = 79L;
    static final long RETIRED_EGG = 530L;
    static final LocalDate LAST_SURVEY = LocalDate.of(2026, 11, 6);

    String token;

    @BeforeEach
    void setUpCatalog() throws Exception {
        CatalogFixture.load(dslContext);
        token = issueGuestToken();
    }

    @Test
    @DisplayName("기간을 고르지 않으면 마지막 조사일부터 1년치 매장 가격을 비교 단위로 준다")
    void storePriceTrend() throws Exception {
        // given
        saveStoreReference(dslContext, SHIN_RAMEN, LAST_SURVEY, 4150, "830.00", 300);
        saveStoreReference(dslContext, SHIN_RAMEN, LAST_SURVEY.minusMonths(3), 4003, "800.60", 300);
        saveStoreReference(dslContext, SHIN_RAMEN, LAST_SURVEY.minusYears(1), 3900, "780.00", 300);
        saveStoreReference(dslContext, SHIN_RAMEN, LAST_SURVEY.minusYears(1).minusDays(1), 3000, "600.00", 300);
        saveOnlineReference(dslContext, SHIN_RAMEN, LAST_SURVEY.plusDays(1), 3500, "700.00", 30);

        // when
        ResultActions oneYear = trend(SHIN_RAMEN, "");
        ResultActions threeMonths = trend(SHIN_RAMEN, "?period=3M");

        // then
        oneYear.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.kind").value("PRICE"))
                .andExpect(jsonPath("$.data.title").value("신라면(5개입) 가격 흐름"))
                .andExpect(jsonPath("$.data.unitLabel").value("개당"))
                .andExpect(jsonPath("$.data.source").value("CHAMGAGYEOK"))
                .andExpect(jsonPath("$.data.points[*].value").value(contains(780, 801, 830)))
                .andExpect(jsonPath("$.data.points[0].date").value("2025-11-06"))
                .andExpect(jsonPath("$.data.changePct").value(6.4));
        threeMonths.andExpect(jsonPath("$.data.points[*].value").value(contains(801, 830)));
    }

    @Test
    @DisplayName("매장 가격이 없으면 온라인 가격을 주고, 판매글이 적은 날은 뺀다")
    void onlineTrendWithoutStorePrice() throws Exception {
        // given
        saveOnlineReference(dslContext, SHIN_RAMEN, LAST_SURVEY.minusDays(1), 3500, "700.00", 30);
        saveOnlineReference(dslContext, SHIN_RAMEN, LAST_SURVEY, 9000, "1800.00", 4);

        // when
        ResultActions response = trend(SHIN_RAMEN, "");

        // then
        response.andExpect(jsonPath("$.data.source").value("ONLINE"))
                .andExpect(jsonPath("$.data.points[*].value").value(contains(700)))
                .andExpect(jsonPath("$.data.changePct").isEmpty());
    }

    @Test
    @DisplayName("비교 단위로 바꾼 가격이 없는 상품은 NONE이다")
    void noUnitPrice() throws Exception {
        // given
        saveStoreReference(dslContext, SHIN_RAMEN, LAST_SURVEY, 4150, null, 300);

        // when
        ResultActions response = trend(SHIN_RAMEN, "");

        // then
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.kind").value("NONE"))
                .andExpect(jsonPath("$.data.title").value("신라면(5개입) 가격 흐름"))
                .andExpect(jsonPath("$.data.points").isEmpty())
                .andExpect(jsonPath("$.data.source").isEmpty());
    }

    @Test
    @DisplayName("없는 상품과 사용을 중지한 상품은 404, 고를 수 없는 기간은 400이다")
    void unknownProductAndInvalidPeriod() throws Exception {
        // given
        saveStoreReference(dslContext, RETIRED_EGG, LAST_SURVEY, 4150, "830.00", 300);

        // when, then
        trend(99999L, "").andExpect(status().isNotFound());
        trend(RETIRED_EGG, "").andExpect(status().isNotFound());
        trend(SHIN_RAMEN, "?period=2Y").andExpect(status().isBadRequest());
    }

    private ResultActions trend(long productId, String query) throws Exception {
        return mockMvc.perform(get("/api/v1/products/" + productId + "/trend" + query)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }
}
