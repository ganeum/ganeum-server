package com.ganeum.pricecheck.controller;

import static com.ganeum.catalog.ReferenceFixture.saveItemPrice;
import static com.ganeum.catalog.ReferenceFixture.saveJudgeBand;
import static com.ganeum.catalog.ReferenceFixture.saveOnlineReference;
import static com.ganeum.catalog.ReferenceFixture.saveStoreReference;
import static com.ganeum.global.jooq.Tables.ITEM;
import static com.ganeum.global.jooq.Tables.PRICE_CHECK;
import static com.ganeum.global.jooq.Tables.PRODUCT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.catalog.ProductSource;
import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.test.web.servlet.ResultActions;

@DisplayName("상품을 고른 가격 판정 API")
class PriceCheckApiTest extends PriceCheckApiTestSupport {

    @Test
    @DisplayName("참가격 상품은 매장과 온라인을 따로 판정하고, 응답 그대로 저장한다")
    void judgesStoreAndOnlineSeparately() throws Exception {
        // given
        LocalDate surveyDate = today.minusDays(40);
        LocalDate onlineDate = today.minusDays(12);
        saveStoreReference(dslContext, MAEIL_MILK, surveyDate, 2850, "316.67", 412);
        saveOnlineReference(dslContext, MAEIL_MILK, onlineDate, 2690, "298.89", 31);

        // when
        ResultActions response = check(memberToken, milkCheck(2980));

        // then
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("JUDGED"))
                .andExpect(jsonPath("$.data.item.name").value("우유"))
                .andExpect(jsonPath("$.data.item.iconKey").value("우유"))
                .andExpect(jsonPath("$.data.product.id").value(MAEIL_MILK))
                .andExpect(jsonPath("$.data.product.size").value("900ml"))
                .andExpect(jsonPath("$.data.input.price").value(2980))
                .andExpect(jsonPath("$.data.input.priceLabel").value("REGULAR"))
                .andExpect(jsonPath("$.data.input.size.unit").value("ML"))
                .andExpect(jsonPath("$.data.input.quantity").value(1))
                .andExpect(jsonPath("$.data.unit.label").value("100ml당"))
                .andExpect(jsonPath("$.data.unit.userUnitPrice").value(331))
                .andExpect(jsonPath("$.data.primarySource").value("CHAMGAGYEOK"))
                .andExpect(jsonPath("$.data.judgments", hasSize(2)))
                .andExpect(jsonPath("$.data.judgments[0].source").value("CHAMGAGYEOK"))
                .andExpect(jsonPath("$.data.judgments[0].kind").value("FORMAL"))
                .andExpect(jsonPath("$.data.judgments[0].verdict").value("NORMAL"))
                .andExpect(jsonPath("$.data.judgments[0].diffPct").value(4.5))
                .andExpect(jsonPath("$.data.judgments[0].bandPct").value(5.0))
                .andExpect(jsonPath("$.data.judgments[0].basisUnitPrice").value(317))
                .andExpect(jsonPath("$.data.judgments[0].basisLabel").value("전국 412곳 중앙값"))
                .andExpect(jsonPath("$.data.judgments[0].sample.stores").value(412))
                .andExpect(jsonPath("$.data.judgments[0].fewSamples").value(false))
                .andExpect(jsonPath("$.data.judgments[0].asOf").value(surveyDate.toString()))
                .andExpect(jsonPath("$.data.judgments[1].source").value("ONLINE"))
                .andExpect(jsonPath("$.data.judgments[1].verdict").value("EXPENSIVE"))
                .andExpect(jsonPath("$.data.judgments[1].sample.posts").value(31))
                .andExpect(jsonPath("$.data.sentence")
                        .value("%s 마트 정가로는 보통이에요. %s 온라인 판매가로는 비싼 편이에요."
                                .formatted(monthDay(surveyDate), monthDay(onlineDate))))
                .andExpect(jsonPath("$.data.notFoundReason").doesNotExist());
        Map<String, Object> responseData = read(response, "$.data");
        assertThat(dslContext.fetchSingle(PRICE_CHECK)).satisfies(saved -> {
            assertThat(saved.getId()).isEqualTo(((Number) responseData.remove("id")).longValue());
            assertThat(JsonPath.<Map<String, Object>>read(saved.getResult().data(), "$"))
                    .isEqualTo(responseData);
            assertThat(saved.getAccountId()).isEqualTo(MEMBER_ID);
            assertThat(saved.getProductId()).isEqualTo(MAEIL_MILK);
            assertThat(saved.getVia()).isEqualTo("DIRECT");
            assertThat(saved.getVerdict()).isEqualTo("NORMAL");
            assertThat(saved.getUserUnitPrice()).isEqualByComparingTo("331.11");
            assertThat(saved.getBasisUnitPrice()).isEqualByComparingTo("316.67");
        });
    }

    @Test
    @DisplayName("100ml 값이 나누어떨어지지 않아도 기준가보다 정확히 5% 싸면 싸다")
    void exactlyFivePercentCheaper() throws Exception {
        // given
        saveStoreReference(dslContext, MAEIL_MILK, today, 3000, "333.33", 412);

        // when, then
        check(memberToken, milkCheck(2850))
                .andExpect(jsonPath("$.data.judgments[0].diffPct").value(-5.0))
                .andExpect(jsonPath("$.data.judgments[0].verdict").value("CHEAP"));
        check(memberToken, milkCheck(2851))
                .andExpect(jsonPath("$.data.judgments[0].verdict").value("NORMAL"));
    }

    @Test
    @DisplayName("판매가가 반올림된 기준가는 저장된 단위가격으로 비교한다")
    void usesSavedUnitPriceWhenPriceWasRounded() throws Exception {
        // given: 중앙값 2,987.5원이 2,988원으로 저장됐다
        saveStoreReference(dslContext, MAEIL_MILK, today, 2988, "331.94", 412);

        // when, then: 3,137원은 2,987.5원보다 5% 넘게 비싸지만, 2,988원보다는 5%보다 적게 비싸다
        check(memberToken, milkCheck(3137))
                .andExpect(jsonPath("$.data.judgments[0].verdict").value("EXPENSIVE"));
    }

    @Test
    @DisplayName("상품으로 나누지 않는 KAMIS 품목은 품목 기준가로 판정하고, 비회원도 판정할 수 있다")
    void judgesKamisItemWithoutProduct() throws Exception {
        // given: 배추의 폭을 아직 구하지 못해 기본 폭 15%를 쓴다
        saveItemPrice(dslContext, CABBAGE, today.minusDays(1), "4000");
        String guestToken = issueGuestToken();

        // when
        ResultActions response = check(guestToken, cabbageCheck(3400));

        // then
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("JUDGED"))
                .andExpect(jsonPath("$.data.product").isEmpty())
                .andExpect(jsonPath("$.data.primarySource").value("KAMIS"))
                .andExpect(jsonPath("$.data.judgments", hasSize(1)))
                .andExpect(jsonPath("$.data.judgments[0].verdict").value("CHEAP"))
                .andExpect(jsonPath("$.data.judgments[0].bandPct").value(15.0))
                .andExpect(jsonPath("$.data.judgments[0].basisLabel").value("전국 50곳 평균"))
                .andExpect(
                        jsonPath("$.data.sentence").value(monthDay(today.minusDays(1)) + " 시장과 마트 조사 가격으로는 싼 편이에요."));
    }

    @Test
    @DisplayName("품목에서 구한 폭이 있으면 기본 폭 대신 쓴다")
    void usesMeasuredBand() throws Exception {
        // given
        saveItemPrice(dslContext, CABBAGE, today.minusDays(1), "4000");
        saveJudgeBand(dslContext, CABBAGE, ProductSource.KAMIS, "22.5");

        // when, then
        check(memberToken, cabbageCheck(3400))
                .andExpect(jsonPath("$.data.judgments[0].verdict").value("NORMAL"))
                .andExpect(jsonPath("$.data.judgments[0].bandPct").value(22.5));
    }

    @Test
    @DisplayName("판매글이 5개보다 적은 온라인 가격과 오래된 매장 가격은 판정에 쓰지 않는다")
    void ignoresWeakOrOldPrices() throws Exception {
        // given
        saveStoreReference(dslContext, MAEIL_MILK, today.minusDays(91), 2850, "316.67", 412);
        saveOnlineReference(dslContext, MAEIL_MILK, today.minusDays(12), 2690, "298.89", 4);

        // when
        ResultActions response = check(memberToken, milkCheck(2980));

        // then
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("NOT_FOUND"))
                .andExpect(jsonPath("$.data.notFoundReason").value("NO_COMPARABLE_DATA"))
                .andExpect(jsonPath("$.data.judgments", hasSize(0)))
                .andExpect(jsonPath("$.data.id").doesNotExist())
                .andExpect(jsonPath("$.data.sentence").value("비교할 수 있는 가격 근거가 없어요."));
        assertThat(dslContext.fetchCount(PRICE_CHECK)).isZero();
    }

    @Test
    @DisplayName("없거나 사용을 중지한 품목과 상품, 다른 품목의 상품은 404다")
    void unknownTarget() throws Exception {
        // given
        dslContext.update(ITEM).set(ITEM.RETIRED, true).where(ITEM.ID.eq(APPLE)).execute();
        dslContext
                .update(PRODUCT)
                .set(PRODUCT.RETIRED, true)
                .where(PRODUCT.ID.eq(NEOGURI))
                .execute();

        // when, then
        for (String target : new String[] {
            "\"itemId\": 99999",
            "\"itemId\": " + APPLE,
            "\"itemId\": " + MILK + ", \"productId\": 99999",
            "\"itemId\": " + RAMEN + ", \"productId\": " + NEOGURI,
            "\"itemId\": " + MILK + ", \"productId\": " + SHIN_RAMEN
        }) {
            check(memberToken, "{%s, \"size\": {\"amount\": 1, \"unit\": \"EA\"}, \"price\": 1000}".formatted(target))
                    .andExpect(status().isNotFound())
                    .andExpect(jsonPath("$.code").value("ERR_NOT_FOUND"));
        }
    }

    @Test
    @DisplayName("비교 단위로 바꿀 수 없는 규격이면 어떻게 입력할지 알려 주는 400이다")
    void guidesUnconvertibleSize() throws Exception {
        // given: 사과를 개수로 비교한다
        dslContext
                .update(ITEM)
                .set(ITEM.COMPARE_AMOUNT, BigDecimal.TEN)
                .set(ITEM.COMPARE_UNIT, "EA")
                .set(ITEM.COMPARE_LABEL, "10개")
                .where(ITEM.ID.eq(APPLE))
                .execute();
        String message = "사과 가격은 개수로 비교해요. 규격에 몇 개인지 입력해 주세요.";

        // when
        ResultActions response = check(memberToken, """
                {"itemId": %d, "size": {"amount": 1, "unit": "KG"}, "price": 9900}
                """.formatted(APPLE));

        // then
        response.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ERR_VALIDATION"))
                .andExpect(jsonPath("$.detail").value(message))
                .andExpect(jsonPath("$.errors[0].field").value("size"))
                .andExpect(jsonPath("$.errors[0].message").value(message));
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            {"size": {"amount": 1, "unit": "EA"}, "price": 1000}                             | itemId
            {"itemId": 1, "price": 1000}                                                     | size
            {"itemId": 1, "size": {"amount": 0, "unit": "EA"}, "price": 1000}                | size.amount
            {"itemId": 1, "size": {"amount": 1, "unit": "근"}, "price": 1000}                 | size.unit
            {"itemId": 1, "size": {"amount": 1, "unit": "EA"}}                               | price
            {"itemId": 1, "size": {"amount": 1, "unit": "EA"}, "price": 0}                   | price
            {"itemId": 1, "size": {"amount": 1, "unit": "EA"}, "price": 10000001}            | price
            {"itemId": 1, "size": {"amount": 1, "unit": "EA"}, "price": 1, "quantity": 100}  | quantity
            {"itemId": 127, "size": {"amount": 0.01, "unit": "G"}, "price": 10000000}        | size
            """)
    @DisplayName("필수 값이 없거나 범위를 벗어나면 400이다")
    void invalidInput(String requestBody, String invalidField) throws Exception {
        // when
        ResultActions response = check(memberToken, requestBody);

        // then
        response.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ERR_VALIDATION"))
                .andExpect(jsonPath("$.errors[0].field").value(invalidField));
    }

    private static String monthDay(LocalDate date) {
        return date.format(DateTimeFormatter.ofPattern("M월 d일"));
    }
}
