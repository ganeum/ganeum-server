package com.ganeum.pricecheck.controller;

import static com.ganeum.catalog.ReferenceFixture.saveStoreReference;
import static com.ganeum.global.jooq.Tables.PRICE_CHECK;
import static com.ganeum.global.jooq.Tables.PRODUCT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;
import org.jooq.JSON;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

@DisplayName("판정 다시 보기 API")
class PriceCheckDetailApiTest extends PriceCheckApiTestSupport {

    @BeforeEach
    void saveMilkPrice() {
        saveStoreReference(dslContext, MAEIL_MILK, today.minusDays(27), 2850, "316.67", 412);
    }

    @Test
    @DisplayName("기준가와 상품 이름이 바뀌어도 처음 판정과 똑같이 보여 준다")
    void showsJudgmentAsItWas() throws Exception {
        // given
        ResultActions checked = check(memberToken, milkCheck(2980));
        Map<String, Object> firstResult = read(checked, "$.data");
        saveStoreReference(dslContext, MAEIL_MILK, today, 1000, "111.11", 412);
        dslContext
                .update(PRODUCT)
                .set(PRODUCT.NAME, "새 이름")
                .where(PRODUCT.ID.eq(MAEIL_MILK))
                .execute();

        // when
        ResultActions response = getPriceCheck(memberToken, idOf(checked));

        // then
        response.andExpect(status().isOk());
        Map<String, Object> reviewedResult = read(response, "$.data");
        assertThat(reviewedResult).isEqualTo(firstResult);
    }

    @Test
    @DisplayName("응답 형식이 바뀌기 전에 저장한 판정도 저장한 필드를 빠뜨리지 않는다")
    void keepsFieldsOfOldFormat() throws Exception {
        // given
        ResultActions checked = check(memberToken, milkCheck(2980));
        dslContext
                .update(PRICE_CHECK)
                .set(PRICE_CHECK.RESULT, JSON.valueOf("{\"status\": \"JUDGED\", \"oldField\": 3}"))
                .execute();

        // when, then
        getPriceCheck(memberToken, idOf(checked))
                .andExpect(jsonPath("$.data.id").value(idOf(checked)))
                .andExpect(jsonPath("$.data.oldField").value(3));
    }

    @Test
    @DisplayName("다른 회원의 판정은 403이고, 없는 판정은 404다")
    void cannotSeeOthersJudgment() throws Exception {
        // given
        int othersId = idOf(check(accessTokenService.issueAccessToken(OTHER_MEMBER_ID), milkCheck(2980)));

        // when, then
        getPriceCheck(memberToken, othersId)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ERR_FORBIDDEN"))
                .andExpect(jsonPath("$.data").doesNotExist());
        getPriceCheck(memberToken, 999_999)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ERR_NOT_FOUND"));
    }

    @Test
    @DisplayName("비회원은 판정할 수 있지만, 자기가 한 판정도 다시 볼 수 없다")
    void guestCannotReview() throws Exception {
        // given
        String guestToken = issueGuestToken();
        int id = idOf(check(guestToken, milkCheck(2980)).andExpect(status().isOk()));

        // when, then
        getPriceCheck(guestToken, id)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("ERR_FORBIDDEN"));
    }

    private ResultActions getPriceCheck(String token, int id) throws Exception {
        return send(token, get(PRICE_CHECKS + "/{id}", id));
    }

    private static int idOf(ResultActions checked) throws Exception {
        return read(checked, "$.data.id");
    }
}
