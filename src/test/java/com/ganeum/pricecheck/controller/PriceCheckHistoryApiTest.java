package com.ganeum.pricecheck.controller;

import static com.ganeum.catalog.ReferenceFixture.saveItemPrice;
import static com.ganeum.catalog.ReferenceFixture.saveItemRange;
import static com.ganeum.catalog.ReferenceFixture.saveStoreReference;
import static com.ganeum.global.jooq.Tables.PRICE_CHECK;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.catalog.ProductSource;
import java.time.LocalDateTime;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.test.web.servlet.ResultActions;

@DisplayName("판정 이력 API")
class PriceCheckHistoryApiTest extends PriceCheckApiTestSupport {

    @BeforeEach
    void savePrices() {
        saveStoreReference(dslContext, MAEIL_MILK, today.minusDays(27), 2850, "316.67", 412);
        saveItemPrice(dslContext, CABBAGE, today.minusDays(1), "4000");
        saveItemRange(dslContext, RAMEN, ProductSource.CHAMGAGYEOK, today.minusDays(27), "790", "1160");
    }

    @Test
    @DisplayName("최근 판정부터 이름, 입력한 가격, 기본 원천의 판정을 준다")
    void listsLatestFirst() throws Exception {
        // given
        check(memberToken, milkCheck(2980));
        check(memberToken, cabbageCheck(3200));
        check(memberToken, """
                {"itemId": %d, "size": {"amount": 5, "unit": "EA"}, "quantity": 2, "price": 9000}
                """.formatted(RAMEN));
        dslContext
                .update(PRICE_CHECK)
                .set(PRICE_CHECK.CREATED_AT, LocalDateTime.of(2026, 11, 24, 1, 31))
                .execute();

        // when
        ResultActions response = history(memberToken, "");

        // then
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[*].label", contains("라면 5개 × 2", "배추 1포기", "매일우유 오리지널(900ml)")))
                .andExpect(jsonPath("$.data.items[*].price", contains(9000, 3200, 2980)))
                .andExpect(jsonPath("$.data.items[*].verdict", contains("REFERENCE", "CHEAP", "NORMAL")))
                .andExpect(jsonPath("$.data.items[1].item.id").value(CABBAGE))
                .andExpect(jsonPath("$.data.items[1].item.iconKey").value("배추"))
                .andExpect(jsonPath("$.data.items[0].createdAt").value("2026-11-24T10:31:00+09:00"))
                .andExpect(jsonPath("$.data.nextCursor").isEmpty());
    }

    @Test
    @DisplayName("limit보다 많으면 nextCursor로 겹치거나 빠지지 않게 끝까지 넘겨 본다")
    void pagesThroughHistory() throws Exception {
        // given
        for (int price = 3001; price <= 3005; price++) {
            check(memberToken, cabbageCheck(price)).andExpect(status().isOk());
        }

        // when
        ResultActions firstPage = history(memberToken, "?limit=2");

        // then
        firstPage.andExpect(jsonPath("$.data.items[*].price", contains(3005, 3004)));

        // when: 첫 페이지를 본 뒤 새로 판정하고, 받은 cursor로 다음 페이지를 읽는다
        check(memberToken, cabbageCheck(3006)).andExpect(status().isOk());
        String nextCursor = read(firstPage, "$.data.nextCursor");
        ResultActions secondPage = history(memberToken, "?limit=2&cursor=" + nextCursor);

        // then
        secondPage.andExpect(jsonPath("$.data.items[*].price", contains(3003, 3002)));

        // when: 마지막 페이지를 읽는다
        String lastCursor = read(secondPage, "$.data.nextCursor");
        ResultActions lastPage = history(memberToken, "?limit=2&cursor=" + lastCursor);

        // then
        lastPage.andExpect(jsonPath("$.data.items[*].price", contains(3001)))
                .andExpect(jsonPath("$.data.nextCursor").isEmpty());
    }

    @Test
    @DisplayName("다른 회원의 판정은 나오지 않고, 남의 cursor를 써도 내 판정만 나온다")
    void showsOnlyMine() throws Exception {
        // given
        String otherToken = accessTokenService.issueAccessToken(OTHER_MEMBER_ID);
        check(memberToken, cabbageCheck(3001));
        check(otherToken, cabbageCheck(5001));
        check(otherToken, cabbageCheck(5002));
        String othersCursor = read(history(otherToken, "?limit=1"), "$.data.nextCursor");

        // when, then
        history(memberToken, "").andExpect(jsonPath("$.data.items[*].price", contains(3001)));
        history(memberToken, "?cursor=" + othersCursor).andExpect(jsonPath("$.data.items[*].price", contains(3001)));
    }

    @Test
    @DisplayName("판정한 적이 없으면 빈 목록이고, 비회원은 403이다")
    void emptyOrGuest() throws Exception {
        // when, then
        history(memberToken, "").andExpect(jsonPath("$.data.items", hasSize(0)));
        history(issueGuestToken(), "").andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @ValueSource(strings = {"?limit=0", "?limit=101", "?limit=many", "?cursor=broken"})
    @DisplayName("limit이 1~100이 아니거나 cursor가 깨졌으면 400이다")
    void invalidPage(String query) throws Exception {
        // when, then
        history(memberToken, query)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ERR_VALIDATION"));
    }

    private ResultActions history(String token, String query) throws Exception {
        return send(token, get(PRICE_CHECKS + query));
    }
}
