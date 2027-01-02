package com.ganeum.source.controller;

import static com.ganeum.catalog.ReferenceFixture.saveStoreReference;
import static com.ganeum.catalog.ReferenceFixture.saveTrendPoint;
import static com.ganeum.global.jooq.Tables.ITEM;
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

@DisplayName("품목 가격 추이 API")
class ItemTrendApiTest extends IntegrationTestSupport {

    static final long ZUCCHINI = 11L;
    static final long MILK = 141L;
    static final long RAMEN = 115L;
    static final long SAMYANG_RAMEN = 78L;
    static final long SHIN_RAMEN = 79L;
    static final long YEOL_RAMEN = 81L;
    static final long TEUMSAE_RAMEN = 85L;

    String token;

    @BeforeEach
    void setUpCatalog() throws Exception {
        CatalogFixture.load(dslContext);
        token = issueGuestToken();
    }

    @Test
    @DisplayName("KAMIS 추이는 마지막 조사일부터 고른 기간만큼의 가격과 변동률을 준다")
    void kamisPriceTrend() throws Exception {
        // given
        saveTrendPoint(dslContext, ZUCCHINI, "KAMIS", LocalDate.of(2026, 8, 16), "9999");
        saveTrendPoint(dslContext, ZUCCHINI, "KAMIS", LocalDate.of(2026, 8, 17), "2040");
        saveTrendPoint(dslContext, ZUCCHINI, "KAMIS", LocalDate.of(2026, 10, 1), "2110.50");
        saveTrendPoint(dslContext, ZUCCHINI, "KAMIS", LocalDate.of(2026, 11, 17), "1975");

        // when
        ResultActions threeMonths = trend(ZUCCHINI, "");
        ResultActions oneYear = trend(ZUCCHINI, "?period=1Y");

        // then
        threeMonths
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.kind").value("PRICE"))
                .andExpect(jsonPath("$.data.title").value("애호박 가격 흐름"))
                .andExpect(jsonPath("$.data.unitLabel").value("1개당"))
                .andExpect(jsonPath("$.data.source").value("KAMIS"))
                .andExpect(jsonPath("$.data.points[*].value").value(contains(2040, 2111, 1975)))
                .andExpect(jsonPath("$.data.points[0].date").value("2026-08-17"))
                .andExpect(jsonPath("$.data.changePct").value(-3.2));
        oneYear.andExpect(jsonPath("$.data.points.length()").value(4));
    }

    @Test
    @DisplayName("상품이 있는 품목의 제목에는 전체를 붙인다")
    void titleOfItemWithProducts() throws Exception {
        // given
        saveTrendPoint(dslContext, MILK, "KAMIS", LocalDate.of(2026, 11, 17), "300");

        // when
        ResultActions response = trend(MILK, "");

        // then
        response.andExpect(jsonPath("$.data.title").value("우유 전체 가격 흐름"))
                .andExpect(jsonPath("$.data.unitLabel").value("100ml당"))
                .andExpect(jsonPath("$.data.changePct").isEmpty());
    }

    @Test
    @DisplayName("KOSIS 추이는 단위 없이 지수를 주고, 한 달을 골라도 비교할 지난달이 들어간다")
    void kosisIndexTrend() throws Exception {
        // given
        saveTrendPoint(dslContext, RAMEN, "KOSIS", LocalDate.of(2026, 9, 1), "100");
        saveTrendPoint(dslContext, RAMEN, "KOSIS", LocalDate.of(2026, 10, 1), "101.50");
        saveTrendPoint(dslContext, RAMEN, "KOSIS", LocalDate.of(2026, 11, 1), "102.25");

        // when
        ResultActions response = trend(RAMEN, "?period=1M");

        // then
        response.andExpect(jsonPath("$.data.kind").value("INDEX"))
                .andExpect(jsonPath("$.data.title").value("라면 물가 흐름"))
                .andExpect(jsonPath("$.data.unitLabel").isEmpty())
                .andExpect(jsonPath("$.data.points[*].value").value(contains(101.5, 102.25)))
                .andExpect(jsonPath("$.data.changePct").value(0.7));
    }

    @Test
    @DisplayName("참가격 추이는 지수로 주고, 제목에 그 기간의 변화를 비교한 상품이 몇 개인지 적는다")
    void storeIndexTrend() throws Exception {
        // given: 틈새라면은 매장이 적고, 삼양라면은 한 번만 조사해서 비교하지 못했다
        dslContext
                .update(ITEM)
                .set(ITEM.TREND_SOURCE, "CHAMGAGYEOK")
                .where(ITEM.ID.eq(RAMEN))
                .execute();
        saveTrendPoint(dslContext, RAMEN, "CHAMGAGYEOK", LocalDate.of(2026, 10, 1), "100");
        saveTrendPoint(dslContext, RAMEN, "CHAMGAGYEOK", LocalDate.of(2026, 11, 1), "103.20");
        LocalDate october = LocalDate.of(2026, 10, 9);
        LocalDate november = LocalDate.of(2026, 11, 6);
        saveStoreReference(dslContext, SHIN_RAMEN, october, 4150, "830.00", 300);
        saveStoreReference(dslContext, SHIN_RAMEN, november, 4150, "830.00", 300);
        saveStoreReference(dslContext, YEOL_RAMEN, october, 3950, "790.00", 10);
        saveStoreReference(dslContext, YEOL_RAMEN, november, 3950, "790.00", 10);
        saveStoreReference(dslContext, TEUMSAE_RAMEN, october, 4500, "900.00", 9);
        saveStoreReference(dslContext, TEUMSAE_RAMEN, november, 4500, "900.00", 9);
        saveStoreReference(dslContext, SAMYANG_RAMEN, november, 4000, "800.00", 300);

        // when
        ResultActions response = trend(RAMEN, "");

        // then
        response.andExpect(jsonPath("$.data.kind").value("INDEX"))
                .andExpect(jsonPath("$.data.title").value("라면 상품 2개의 가격 변화"))
                .andExpect(jsonPath("$.data.source").value("CHAMGAGYEOK"))
                .andExpect(jsonPath("$.data.unitLabel").isEmpty())
                .andExpect(jsonPath("$.data.changePct").value(3.2));
    }

    @Test
    @DisplayName("추이 자료가 없는 품목은 NONE이고, 품목이 없으면 404, 기간이 틀리면 400이다")
    void noTrendUnknownItemAndInvalidPeriod() throws Exception {
        // given: 추이 출처를 바꾸기 전의 점은 보여 주지 않는다
        saveTrendPoint(dslContext, RAMEN, "KAMIS", LocalDate.of(2026, 11, 17), "900");

        // when, then
        trend(RAMEN, "")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.kind").value("NONE"))
                .andExpect(jsonPath("$.data.points").isEmpty())
                .andExpect(jsonPath("$.data.source").isEmpty());
        trend(99999L, "").andExpect(status().isNotFound());
        trend(RAMEN, "?period=2M").andExpect(status().isBadRequest());
    }

    private ResultActions trend(long itemId, String query) throws Exception {
        return mockMvc.perform(
                get("/api/v1/items/" + itemId + "/trend" + query).header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }
}
