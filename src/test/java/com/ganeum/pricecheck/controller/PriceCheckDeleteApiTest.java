package com.ganeum.pricecheck.controller;

import static com.ganeum.catalog.ReferenceFixture.saveItemPrice;
import static com.ganeum.global.jooq.Tables.PRICE_CHECK;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;

@DisplayName("판정 이력 전체 삭제 API")
class PriceCheckDeleteApiTest extends PriceCheckApiTestSupport {

    @BeforeEach
    void saveCabbagePrice() {
        saveItemPrice(dslContext, CABBAGE, today.minusDays(1), "4000");
    }

    @Test
    @DisplayName("내 판정만 모두 지우고, 지울 판정이 없어도 204다")
    void deletesOnlyMine() throws Exception {
        // given
        check(memberToken, cabbageCheck(3001));
        check(memberToken, cabbageCheck(3002));
        check(accessTokenService.issueAccessToken(OTHER_MEMBER_ID), cabbageCheck(5001));

        // when
        ResultActions response = send(memberToken, delete(PRICE_CHECKS));

        // then
        response.andExpect(status().isNoContent()).andExpect(content().string(""));
        send(memberToken, get(PRICE_CHECKS)).andExpect(jsonPath("$.data.items", hasSize(0)));
        assertThat(dslContext.fetchSingle(PRICE_CHECK).getAccountId()).isEqualTo(OTHER_MEMBER_ID);
        send(memberToken, delete(PRICE_CHECKS)).andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("비회원은 판정 이력을 지울 수 없다")
    void guestCannotDelete() throws Exception {
        // given
        String guestToken = issueGuestToken();
        check(guestToken, cabbageCheck(3001));

        // when, then
        send(guestToken, delete(PRICE_CHECKS)).andExpect(status().isForbidden());
        assertThat(dslContext.fetchCount(PRICE_CHECK)).isEqualTo(1);
    }
}
