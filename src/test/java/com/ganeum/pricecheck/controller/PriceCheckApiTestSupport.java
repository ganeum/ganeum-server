package com.ganeum.pricecheck.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.account.MemberFixture;
import com.ganeum.account.service.AccessTokenService;
import com.ganeum.catalog.CatalogFixture;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

abstract class PriceCheckApiTestSupport extends IntegrationTestSupport {

    static final String PRICE_CHECKS = "/api/v1/price-checks";

    static final long CABBAGE = 1L;
    static final long APPLE = 34L;
    static final long EGG = 50L;
    static final long RAMEN = 115L;
    static final long FRIED_RICE = 127L;
    static final long MILK = 141L;

    static final long NEOGURI = 76L;
    static final long SAMYANG_RAMEN = 78L;
    static final long SHIN_RAMEN = 79L;
    static final long YEOL_RAMEN = 81L;
    static final long TEUMSAE_RAMEN = 85L;
    static final long NAMYANG_MILK = 197L;
    static final long MAEIL_MILK = 202L;

    static final long MEMBER_ID = 7L;
    static final long OTHER_MEMBER_ID = 8L;

    @Autowired
    AccessTokenService accessTokenService;

    LocalDate today;
    String memberToken;

    @BeforeEach
    void setUpCatalogAndMember() {
        CatalogFixture.load(dslContext);
        MemberFixture.save(dslContext, MEMBER_ID);
        MemberFixture.save(dslContext, OTHER_MEMBER_ID);
        memberToken = accessTokenService.issueAccessToken(MEMBER_ID);
        today = LocalDate.now(ZoneId.of("Asia/Seoul"));
    }

    static String milkCheck(int price) {
        return """
                {"itemId": %d, "productId": %d, "size": {"amount": 900, "unit": "ML"}, "price": %d}
                """.formatted(MILK, MAEIL_MILK, price);
    }

    static String cabbageCheck(int price) {
        return """
                {"itemId": %d, "size": {"amount": 1, "unit": "EA"}, "price": %d}
                """.formatted(CABBAGE, price);
    }

    ResultActions check(String token, String requestBody) throws Exception {
        return check(token, UUID.randomUUID().toString(), requestBody);
    }

    ResultActions check(String token, String idempotencyKey, String requestBody) throws Exception {
        return send(
                token,
                post(PRICE_CHECKS)
                        .header("Idempotency-Key", idempotencyKey)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody));
    }

    ResultActions send(String token, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    static <T> T read(ResultActions response, String jsonPath) throws Exception {
        return JsonPath.read(response.andReturn().getResponse().getContentAsString(), jsonPath);
    }
}
