package com.ganeum.pricecheck.controller;

import static com.ganeum.catalog.ReferenceFixture.saveItemPrice;
import static com.ganeum.catalog.ReferenceFixture.saveItemRange;
import static com.ganeum.catalog.ReferenceFixture.saveOnlineReference;
import static com.ganeum.catalog.ReferenceFixture.saveStoreReference;
import static com.ganeum.global.jooq.Tables.PRODUCT;
import static com.ganeum.global.jooq.Tables.PRODUCT_SOURCE_CODE;
import static com.ganeum.source.SourcePriceFixture.link;
import static com.ganeum.source.SourcePriceFixture.saveStorePrice;
import static com.ganeum.source.SourcePriceFixture.saveStorePrices;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.catalog.ProductSource;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

@DisplayName("판정 응답의 매장 위치")
class StorePriceApiTest extends PriceCheckApiTestSupport {

    static final long MILK_GOOD = 9_000_001L;
    static final long OTHER_MILK_GOOD = 9_000_002L;
    static final String STORE_PRICES = "$.data.judgments[0].storePrices";

    LocalDate surveyDate;

    @BeforeEach
    void saveMilkPrices() {
        surveyDate = today.minusDays(20);
        dslContext
                .deleteFrom(PRODUCT_SOURCE_CODE)
                .where(PRODUCT_SOURCE_CODE.PRODUCT_ID.eq(MAEIL_MILK))
                .execute();
        link(dslContext, MAEIL_MILK, ProductSource.CHAMGAGYEOK, String.valueOf(MILK_GOOD), "");
        link(dslContext, MAEIL_MILK, ProductSource.CHAMGAGYEOK, String.valueOf(OTHER_MILK_GOOD), "");
        saveStorePrices(dslContext, MILK_GOOD, surveyDate, 1, 2700, 2850, 2850, 2851);
        saveStorePrices(dslContext, OTHER_MILK_GOOD, surveyDate, 5, 2851, 3000);
        saveStoreReference(dslContext, MAEIL_MILK, surveyDate, 2851, "316.78", 6);
    }

    @Test
    @DisplayName("연결된 참가격 상품을 모두 세고, 세일과 1+1, 다른 조사일은 빼서 합이 표본 수와 같다")
    void countsStoresOfReference() throws Exception {
        // given
        saveStorePrice(dslContext, MILK_GOOD, surveyDate, 7, 1000, true, false);
        saveStorePrice(dslContext, MILK_GOOD, surveyDate, 8, 1000, false, true);
        saveStorePrice(dslContext, MILK_GOOD, surveyDate.minusDays(14), 1, 1000, false, false);

        // when
        ResultActions response = check(memberToken, milkCheck(2850));

        // then: 2,850원과 2,851원에 파는 매장이 두 곳씩이라 가장 흔한 가격은 낮은 쪽이다
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.judgments[0].sample.stores").value(6))
                .andExpect(jsonPath(STORE_PRICES + ".cheaper").value(1))
                .andExpect(jsonPath(STORE_PRICES + ".same").value(2))
                .andExpect(jsonPath(STORE_PRICES + ".pricier").value(3))
                .andExpect(jsonPath(STORE_PRICES + ".commonPrice").value(2850))
                .andExpect(jsonPath(STORE_PRICES + ".commonStores").value(2));
    }

    @Test
    @DisplayName("여러 개를 산 총액이나 개수만 적은 규격도 한 개 값으로 바꿔 비교한다")
    void comparesPriceOfOneProduct() throws Exception {
        // given
        Map<String, Object> onePiece = storePricesOf(check(memberToken, milkCheck(2850)));

        // when
        ResultActions threePieces = check(memberToken, """
                {"itemId": %d, "productId": %d, "size": {"amount": 0.9, "unit": "L"}, "quantity": 3, "price": 8550}
                """.formatted(MILK, MAEIL_MILK));
        ResultActions countedPieces = check(memberToken, """
                {"itemId": %d, "productId": %d, "size": {"amount": 3, "unit": "EA"}, "price": 8550}
                """.formatted(MILK, MAEIL_MILK));

        // then
        assertThat(storePricesOf(threePieces)).isEqualTo(onePiece);
        assertThat(storePricesOf(countedPieces)).isEqualTo(onePiece);
    }

    @Test
    @DisplayName("용량이 커서 단위가격을 소수 둘째 자리까지 구해도 같아지는 가격을 다르게 센다")
    void comparesExactPriceOfLargeProduct() throws Exception {
        // given: 90L이면 2,850원과 2,851원이 모두 100ml당 3.17원이다
        dslContext
                .update(PRODUCT)
                .set(PRODUCT.AMOUNT, new BigDecimal("90000"))
                .where(PRODUCT.ID.eq(MAEIL_MILK))
                .execute();

        // when
        ResultActions response = check(memberToken, """
                {"itemId": %d, "productId": %d, "size": {"amount": 90, "unit": "L"}, "price": 2850}
                """.formatted(MILK, MAEIL_MILK));

        // then
        response.andExpect(jsonPath(STORE_PRICES + ".same").value(2))
                .andExpect(jsonPath(STORE_PRICES + ".pricier").value(3));
    }

    @Test
    @DisplayName("온라인 판정, KAMIS 판정, 품목 범위 참고 판정에는 매장 위치가 없다")
    void onlyForFormalStoreJudgment() throws Exception {
        // given
        saveOnlineReference(dslContext, MAEIL_MILK, today, 2690, "298.89", 31);
        saveItemPrice(dslContext, CABBAGE, today.minusDays(1), "4000");
        saveItemRange(dslContext, MILK, ProductSource.CHAMGAGYEOK, surveyDate, "250", "400");

        // when
        ResultActions withOnline = check(memberToken, milkCheck(2850));
        ResultActions kamis = check(memberToken, cabbageCheck(3400));
        ResultActions reference = check(memberToken, """
                {"itemId": %d, "size": {"amount": 900, "unit": "ML"}, "price": 2850}
                """.formatted(MILK));

        // then
        withOnline
                .andExpect(jsonPath("$.data.judgments", hasSize(2)))
                .andExpect(jsonPath(STORE_PRICES).exists())
                .andExpect(jsonPath("$.data.judgments[1].storePrices").doesNotExist());
        kamis.andExpect(jsonPath("$.data.status").value("JUDGED"))
                .andExpect(jsonPath(STORE_PRICES).doesNotExist());
        reference
                .andExpect(jsonPath("$.data.status").value("JUDGED_REFERENCE"))
                .andExpect(jsonPath(STORE_PRICES).doesNotExist());
    }

    @Test
    @DisplayName("매장 가격이 바뀐 뒤 다시 봐도 판정했을 때의 매장 수를 보여 준다")
    void keepsCountsWhenReviewed() throws Exception {
        // given
        ResultActions checked = check(memberToken, milkCheck(2850));
        saveStorePrice(dslContext, MILK_GOOD, surveyDate, 9, 1000, false, false);

        // when
        ResultActions reviewed = send(
                memberToken,
                get(PRICE_CHECKS + "/{id}", read(checked, "$.data.id").toString()));

        // then
        assertThat(storePricesOf(reviewed)).isEqualTo(storePricesOf(checked));
    }

    private static Map<String, Object> storePricesOf(ResultActions response) throws Exception {
        return read(response, STORE_PRICES);
    }
}
