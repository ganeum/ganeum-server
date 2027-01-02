package com.ganeum.catalog.controller;

import static com.ganeum.catalog.ReferenceFixture.saveItemPrice;
import static com.ganeum.catalog.ReferenceFixture.saveItemRange;
import static com.ganeum.catalog.ReferenceFixture.saveJudgeBand;
import static com.ganeum.catalog.ReferenceFixture.saveTrendPoint;
import static com.ganeum.global.jooq.Tables.ITEM;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.catalog.CatalogFixture;
import com.ganeum.catalog.ProductSource;
import com.ganeum.catalog.ReferenceFixture;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@DisplayName("품목 상세 API")
class ItemDetailApiTest extends IntegrationTestSupport {

    static final long ZUCCHINI = 11L;
    static final long APPLE = 34L;
    static final long EGG = 50L;
    static final long RAMEN = 115L;
    static final long MILK = 141L;

    LocalDate today;
    String token;

    @BeforeEach
    void setUpCatalog() throws Exception {
        CatalogFixture.load(dslContext);
        ReferenceFixture.saveCatalogVersion(dslContext);
        today = LocalDate.now(ZoneId.of("Asia/Seoul"));
        token = issueGuestToken();
    }

    @Test
    @DisplayName("상품으로 나누지 않는 품목은 가장 최근의 전국 기준가를 준다")
    void latestNationalPrice() throws Exception {
        // given
        saveItemPrice(dslContext, ZUCCHINI, today.minusDays(8), "2100");
        saveItemPrice(dslContext, ZUCCHINI, today.minusDays(1), "1979.50");
        saveItemPrice(dslContext, ZUCCHINI, "11", today, "2500");
        saveTrendPoint(dslContext, ZUCCHINI, "KAMIS", today.minusDays(1), "1979.50");

        // when
        ResultActions response = item(ZUCCHINI, null);

        // then
        response.andExpect(status().isOk())
                .andExpect(header().string("X-Catalog-Version", "8e47df3"))
                .andExpect(jsonPath("$.data.item.name").value("애호박"))
                .andExpect(jsonPath("$.data.item.compareUnit").value("1개"))
                .andExpect(jsonPath("$.data.reference.kind").value("PRICE"))
                .andExpect(jsonPath("$.data.reference.unitLabel").value("1개당"))
                .andExpect(jsonPath("$.data.reference.price").value(1980))
                .andExpect(jsonPath("$.data.reference.low").isEmpty())
                .andExpect(jsonPath("$.data.reference.source").value("KAMIS"))
                .andExpect(jsonPath("$.data.reference.asOf")
                        .value(today.minusDays(1).toString()))
                .andExpect(jsonPath("$.data.reference.sample.stores").value(50))
                .andExpect(jsonPath("$.data.reference.sample.products").doesNotExist())
                .andExpect(jsonPath("$.data.trend").value("PRICE"));
    }

    @Test
    @DisplayName("규격으로 환산한 가격을 반올림하기 전 값으로 싸다와 비싸다의 경계를 구한다")
    void verdictEdgesUseUnroundedPrice() throws Exception {
        // given: 1kg에 4,000.04원이면 100g에 400.004원이다
        saveItemPrice(dslContext, APPLE, today, "4000.04");

        // when, then
        item(APPLE, "100G")
                .andExpect(jsonPath("$.data.reference.price").value(400))
                .andExpect(jsonPath("$.data.reference.expensiveAtLeast").value(461));
    }

    @Test
    @DisplayName("기준가와 함께 싸다고 보는 가격과 비싸다고 보는 가격을 품목의 판정 폭으로 계산해 준다")
    void verdictEdgesOfItem() throws Exception {
        // given: 폭을 아직 구하지 못한 애호박에는 KAMIS 기본 폭 15%를 쓴다
        saveItemPrice(dslContext, ZUCCHINI, today, "2000");

        // when, then
        item(ZUCCHINI, null)
                .andExpect(jsonPath("$.data.reference.bandPct").value(15.0))
                .andExpect(jsonPath("$.data.reference.cheapAtMost").value(1700))
                .andExpect(jsonPath("$.data.reference.expensiveAtLeast").value(2300));

        // when, then
        saveJudgeBand(dslContext, ZUCCHINI, ProductSource.KAMIS, "12.3");
        item(ZUCCHINI, "3EA")
                .andExpect(jsonPath("$.data.reference.price").value(6000))
                .andExpect(jsonPath("$.data.reference.bandPct").value(12.3))
                .andExpect(jsonPath("$.data.reference.cheapAtMost").value(5262))
                .andExpect(jsonPath("$.data.reference.expensiveAtLeast").value(6738));
    }

    @Test
    @DisplayName("매장 가격 변화로 추이를 만드는 품목은 추이 종류가 지수다")
    void storeTrendIsIndex() throws Exception {
        // given
        dslContext
                .update(ITEM)
                .set(ITEM.TREND_SOURCE, "CHAMGAGYEOK")
                .where(ITEM.ID.eq(ZUCCHINI))
                .execute();
        saveTrendPoint(dslContext, ZUCCHINI, "CHAMGAGYEOK", LocalDate.of(2026, 11, 1), "100");

        // when
        ResultActions response = item(ZUCCHINI, null);

        // then
        response.andExpect(jsonPath("$.data.trend").value("INDEX"));
    }

    @Test
    @DisplayName("상품으로 나눈 품목은 단위가격 범위를 주고, 북마크에 저장한 규격을 보내면 그 규격으로 환산한다")
    void rangeConvertedToRequestedSize() throws Exception {
        // given: 계란의 비교 단위는 30구다
        saveItemRange(dslContext, EGG, ProductSource.KAMIS, today, "7000", "9001");

        // when, then
        item(EGG, null)
                .andExpect(jsonPath("$.data.item.aliases").value(hasItem("달걀")))
                .andExpect(jsonPath("$.data.reference.kind").value("RANGE"))
                .andExpect(jsonPath("$.data.reference.unitLabel").value("30구당"))
                .andExpect(jsonPath("$.data.reference.low").value(7000))
                .andExpect(jsonPath("$.data.reference.high").value(9001))
                .andExpect(jsonPath("$.data.reference.price").isEmpty())
                .andExpect(jsonPath("$.data.reference.cheapAtMost").isEmpty())
                .andExpect(jsonPath("$.data.reference.sample.products").value(7));
        item(EGG, "10EA")
                .andExpect(jsonPath("$.data.reference.unitLabel").value("10구당"))
                .andExpect(jsonPath("$.data.reference.low").value(2333))
                .andExpect(jsonPath("$.data.reference.high").value(3000));
    }

    @Test
    @DisplayName("저장한 규격으로 환산할 수 없으면 비교 단위로 답한다")
    void unconvertibleSizeFallsBackToCompareUnit() throws Exception {
        // given: 관리자가 사과의 비교 단위를 kg에서 10개로 바꿨다
        dslContext
                .update(ITEM)
                .set(ITEM.COMPARE_AMOUNT, BigDecimal.TEN)
                .set(ITEM.COMPARE_UNIT, "EA")
                .set(ITEM.COMPARE_LABEL, "10개")
                .where(ITEM.ID.eq(APPLE))
                .execute();
        saveItemPrice(dslContext, APPLE, today, "28000");

        // when
        ResultActions response = item(APPLE, "1KG");

        // then
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reference.unitLabel").value("10개당"))
                .andExpect(jsonPath("$.data.reference.price").value(28000));
    }

    @Test
    @DisplayName("판정 출처의 가격을 먼저 쓰고, 오래됐으면 온라인 범위를, 그것도 없으면 NONE을 준다")
    void fallsBackToOnlineThenNone() throws Exception {
        // given: 참가격은 90일, 온라인은 30일이 지나면 쓰지 않는다
        saveItemRange(dslContext, RAMEN, ProductSource.CHAMGAGYEOK, today.minusDays(91), "616", "1160");
        saveItemRange(dslContext, MILK, ProductSource.CHAMGAGYEOK, today.minusDays(90), "315", "932");
        saveItemRange(dslContext, MILK, ProductSource.ONLINE, today.minusDays(12), "290", "900");
        saveItemRange(dslContext, RAMEN, ProductSource.ONLINE, today.minusDays(12), "700", "1500");

        // when, then
        item(MILK, null).andExpect(jsonPath("$.data.reference.source").value("CHAMGAGYEOK"));
        item(RAMEN, null)
                .andExpect(jsonPath("$.data.reference.source").value("ONLINE"))
                .andExpect(jsonPath("$.data.reference.low").value(700));

        // when, then
        saveItemPrice(dslContext, ZUCCHINI, today.minusDays(31), "2100");
        item(ZUCCHINI, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reference.kind").value("NONE"))
                .andExpect(jsonPath("$.data.reference.unitLabel").value("1개당"))
                .andExpect(jsonPath("$.data.reference.source").value("KAMIS"))
                .andExpect(jsonPath("$.data.reference.asOf").isEmpty())
                .andExpect(jsonPath("$.data.trend").value("NONE"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"30", "EA", "0EA", "-1EA", "1.234KG", "30구", "123456789EA"})
    @DisplayName("규격 형식이 틀리면 400이다")
    void invalidSize(String size) throws Exception {
        // when, then
        item(EGG, size).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("없거나 사용을 중지한 품목은 404다")
    void unknownItem() throws Exception {
        // given
        dslContext.update(ITEM).set(ITEM.RETIRED, true).where(ITEM.ID.eq(APPLE)).execute();

        // when, then
        item(99999L, null).andExpect(status().isNotFound());
        item(APPLE, null).andExpect(status().isNotFound());
    }

    private ResultActions item(long itemId, String size) throws Exception {
        MockHttpServletRequestBuilder request =
                get("/api/v1/items/{itemId}", itemId).header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
        if (size != null) {
            request.param("size", size);
        }
        return mockMvc.perform(request);
    }
}
