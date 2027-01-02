package com.ganeum.pricecheck.controller;

import static com.ganeum.catalog.ReferenceFixture.saveItemRange;
import static com.ganeum.catalog.ReferenceFixture.saveOnlineReference;
import static com.ganeum.catalog.ReferenceFixture.saveStoreReference;
import static com.ganeum.global.jooq.Tables.PRICE_CHECK;
import static com.ganeum.global.jooq.Tables.PRODUCT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.catalog.ProductSource;
import java.time.LocalDate;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

@DisplayName("상품을 고르지 않은 참고 판정 API")
class ReferenceJudgmentApiTest extends PriceCheckApiTestSupport {

    LocalDate surveyDate;

    @BeforeEach
    void saveRamenPrices() {
        surveyDate = today.minusDays(27);
        saveStoreReference(dslContext, NEOGURI, surveyDate, 4250, "850", 300);
        saveStoreReference(dslContext, SAMYANG_RAMEN, surveyDate, 3950, "790", 310);
        saveStoreReference(dslContext, SHIN_RAMEN, surveyDate, 4450, "890", 316);
        saveStoreReference(dslContext, YEOL_RAMEN, surveyDate, 3950, "790", 290);
        saveStoreReference(dslContext, TEUMSAE_RAMEN, surveyDate, 5800, "1160", 200);
        saveItemRange(dslContext, RAMEN, ProductSource.CHAMGAGYEOK, surveyDate, "790", "1160");
    }

    @Test
    @DisplayName("품목만 보내면 범위 안의 위치를 알려 주고, 낸 값과 가까운 상품 3개를 준다")
    void positionsPriceInItemRange() throws Exception {
        // when: 한 개에 830원이다
        ResultActions response = check(memberToken, ramenCheck(4150));

        // then
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("JUDGED_REFERENCE"))
                .andExpect(jsonPath("$.data.product").isEmpty())
                .andExpect(jsonPath("$.data.primarySource").value("ITEM_RANGE"))
                .andExpect(jsonPath("$.data.judgments", hasSize(1)))
                .andExpect(jsonPath("$.data.judgments[0].source").value("ITEM_RANGE"))
                .andExpect(jsonPath("$.data.judgments[0].kind").value("REFERENCE"))
                .andExpect(jsonPath("$.data.judgments[0].verdict").value("REFERENCE"))
                .andExpect(jsonPath("$.data.judgments[0].range.low").value(790))
                .andExpect(jsonPath("$.data.judgments[0].range.high").value(1160))
                .andExpect(jsonPath("$.data.judgments[0].position").value("LOW"))
                .andExpect(jsonPath("$.data.judgments[0].sample.products").value(7))
                .andExpect(jsonPath("$.data.judgments[0].diffPct").doesNotExist())
                .andExpect(jsonPath("$.data.judgments[0].asOf").value(surveyDate.toString()))
                .andExpect(jsonPath("$.data.sentence")
                        .value("%d월 %d일에 조사한 라면 상품 7개 중에서 싼 쪽이에요."
                                .formatted(surveyDate.getMonthValue(), surveyDate.getDayOfMonth())))
                .andExpect(jsonPath("$.data.likely[*].id", contains(76, 78, 81)))
                .andExpect(jsonPath("$.data.likely[0].label").value("너구리(5개입)"))
                .andExpect(jsonPath("$.data.more").value(true));
        assertThat(dslContext.fetchSingle(PRICE_CHECK)).satisfies(saved -> {
            assertThat(saved.getStatus()).isEqualTo("JUDGED_REFERENCE");
            assertThat(saved.getVerdict()).isEqualTo("REFERENCE");
            assertThat(saved.getPrimarySource()).isEqualTo("ITEM_RANGE");
            assertThat(saved.getBasisUnitPrice()).isNull();
        });
    }

    @Test
    @DisplayName("품목에 상품이 셋뿐이면 다른 상품 버튼을 보여 주지 않고, 사용을 중지한 상품은 권하지 않는다")
    void noMoreProducts() throws Exception {
        // given
        dslContext
                .update(PRODUCT)
                .set(PRODUCT.RETIRED, true)
                .where(PRODUCT.ITEM_ID.eq(RAMEN), PRODUCT.ID.notIn(SAMYANG_RAMEN, SHIN_RAMEN, TEUMSAE_RAMEN))
                .execute();

        // when, then
        check(memberToken, ramenCheck(4150))
                .andExpect(jsonPath("$.data.likely[*].id", contains(78, 79, 85)))
                .andExpect(jsonPath("$.data.more").value(false));
    }

    @Test
    @DisplayName("목록에 없다고 하면 상품을 권하지 않고, 정리한 이름을 함께 저장한다")
    void savesNameOfUnlistedProduct() throws Exception {
        // when
        ResultActions response = check(memberToken, """
                {"itemId": %d, "notListed": true, "productName": "까르보 불닭볶음면 (130g)",
                 "size": {"amount": 130, "unit": "G"}, "quantity": 5, "price": 5750}
                """.formatted(RAMEN));

        // then: 130g짜리 5개라 한 개에 1,150원이다
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("JUDGED_REFERENCE"))
                .andExpect(jsonPath("$.data.unit.userUnitPrice").value(1150))
                .andExpect(jsonPath("$.data.judgments[0].position").value("HIGH"))
                .andExpect(jsonPath("$.data.likely").doesNotExist())
                .andExpect(jsonPath("$.data.more").doesNotExist());
        assertThat(dslContext.fetchSingle(PRICE_CHECK)).satisfies(saved -> {
            assertThat(saved.getNotListed()).isTrue();
            assertThat(saved.getRecordName()).isEqualTo("까르보불닭볶음면");
        });
    }

    @Test
    @DisplayName("상품을 골랐어도 비교할 기준가가 없으면 품목 범위로 참고 판정을 한다")
    void chosenProductWithoutPrice() throws Exception {
        // given
        long jinRamen = 83L;

        // when, then
        check(memberToken, """
                {"itemId": %d, "productId": %d, "size": {"amount": 5, "unit": "EA"}, "price": 4900}
                """.formatted(RAMEN, jinRamen))
                .andExpect(jsonPath("$.data.status").value("JUDGED_REFERENCE"))
                .andExpect(jsonPath("$.data.product.id").value(jinRamen))
                .andExpect(jsonPath("$.data.judgments[0].position").value("MID"))
                .andExpect(jsonPath("$.data.likely").doesNotExist());
    }

    @Test
    @DisplayName("매장 범위가 오래됐으면 온라인 상품의 범위를 쓰고, 판매글이 5개 이상인 상품만 권한다")
    void fallsBackToOnlineRange() throws Exception {
        // given
        LocalDate onlineDate = today.minusDays(12);
        saveItemRange(dslContext, MILK, ProductSource.CHAMGAGYEOK, today.minusDays(91), "315", "932");
        saveItemRange(dslContext, MILK, ProductSource.ONLINE, onlineDate, "290", "900");
        saveOnlineReference(dslContext, MAEIL_MILK, onlineDate, 2690, "298.89", 31);
        saveOnlineReference(dslContext, NAMYANG_MILK, onlineDate, 2980, "331.11", 4);

        // when, then
        check(memberToken, """
                {"itemId": %d, "size": {"amount": 900, "unit": "ML"}, "price": 2980}
                """.formatted(MILK))
                .andExpect(jsonPath("$.data.judgments[0].range.low").value(290))
                .andExpect(jsonPath("$.data.judgments[0].asOf").value(onlineDate.toString()))
                .andExpect(jsonPath("$.data.likely[*].id", contains((int) MAEIL_MILK)));
    }

    @Test
    @DisplayName("상품과 목록에 없어요를 함께 보내면 400이다")
    void productAndNotListedConflict() throws Exception {
        // when, then
        check(memberToken, """
                {"itemId": %d, "productId": %d, "notListed": true, "size": {"amount": 5, "unit": "EA"}, "price": 4900}
                """.formatted(RAMEN, SHIN_RAMEN))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("notListed"));
    }

    @Test
    @DisplayName("목록에 없는 상품 이름을 풀어 썼을 때 60자를 넘어도 저장한다")
    void savesNameThatGrowsWhenNormalized() throws Exception {
        // given: ㈜는 (주)로 풀린다
        String productName = "㈜가".repeat(30);

        // when, then
        check(memberToken, """
                {"itemId": %d, "notListed": true, "productName": "%s",
                 "size": {"amount": 5, "unit": "EA"}, "price": 4900}
                """.formatted(RAMEN, productName)).andExpect(status().isOk());
        assertThat(dslContext.fetchSingle(PRICE_CHECK).getRecordName()).hasSize(60);
    }

    private static String ramenCheck(int price) {
        return """
                {"itemId": %d, "size": {"amount": 5, "unit": "EA"}, "price": %d}
                """.formatted(RAMEN, price);
    }
}
