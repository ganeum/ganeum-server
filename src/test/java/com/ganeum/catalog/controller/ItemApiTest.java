package com.ganeum.catalog.controller;

import static com.ganeum.global.jooq.Tables.CATALOG_IMPORT;
import static com.ganeum.global.jooq.Tables.CATEGORY;
import static com.ganeum.global.jooq.Tables.ITEM;
import static com.ganeum.global.jooq.Tables.PRODUCT;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.IntegrationTestSupport;
import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;

class ItemApiTest extends IntegrationTestSupport {

    private static final LocalDateTime IMPORTED_AT = LocalDateTime.of(2026, 12, 1, 0, 0);

    String token;

    // 채소 품목 3개(그중 3번은 사용 중지)와 가공식품 품목 2개. 라면(11번)에만 상품 2개(그중 하나는 사용 중지)가 있다.
    @BeforeEach
    void setUpCatalog() throws Exception {
        dslContext
                .insertInto(CATEGORY, CATEGORY.ID, CATEGORY.NAME, CATEGORY.CHIP_ORDER, CATEGORY.JUDGE_SOURCE)
                .values(1L, "채소", 1, "KAMIS")
                .values(6L, "가공식품", 6, "CHAMGAGYEOK")
                .execute();
        dslContext
                .insertInto(
                        ITEM,
                        ITEM.ID,
                        ITEM.CATEGORY_ID,
                        ITEM.SOURCE_NAME,
                        ITEM.DISPLAY_NAME,
                        ITEM.JUDGE_SOURCE,
                        ITEM.COMPARE_AMOUNT,
                        ITEM.COMPARE_UNIT,
                        ITEM.COMPARE_LABEL,
                        ITEM.STANDARD_PACK,
                        ITEM.ICON_KEY,
                        ITEM.RETIRED)
                .values(1L, 1L, "배추", "배추", "KAMIS", BigDecimal.ONE, "EA", "1포기", "1포기", "배추", false)
                .values(2L, 1L, "무", "무", "KAMIS", BigDecimal.ONE, "EA", "1개", "1개", "무", false)
                .values(3L, 1L, "옛 품목", "옛 품목", "KAMIS", BigDecimal.ONE, "EA", "1개", null, null, true)
                .values(10L, 6L, "간장", "간장", "CHAMGAGYEOK", BigDecimal.valueOf(100), "ML", "100ml", null, "간장", false)
                .values(11L, 6L, "라면", "라면", "CHAMGAGYEOK", BigDecimal.ONE, "EA", "개", null, "라면", false)
                .execute();
        dslContext
                .insertInto(
                        PRODUCT,
                        PRODUCT.ID,
                        PRODUCT.ITEM_ID,
                        PRODUCT.ORIGIN,
                        PRODUCT.NAME,
                        PRODUCT.CLEAN_NAME,
                        PRODUCT.SPEC_LABEL,
                        PRODUCT.RETIRED,
                        PRODUCT.CREATED_AT)
                .values(79L, 11L, "CATALOG", "신라면(5개입)", "신라면", "5개", false, IMPORTED_AT)
                .values(80L, 11L, "CATALOG", "옛 라면", "옛라면", "5개", true, IMPORTED_AT)
                .execute();
        dslContext
                .insertInto(
                        CATALOG_IMPORT,
                        CATALOG_IMPORT.VERSION,
                        CATALOG_IMPORT.ITEM_COUNT,
                        CATALOG_IMPORT.PRODUCT_COUNT,
                        CATALOG_IMPORT.IMPORTED_AT)
                .values("8e47df3", 4, 1, IMPORTED_AT)
                .execute();
        token = issueGuestToken();
    }

    @Test
    void walksAllActiveItemsPageByPageWithNextCursor() throws Exception {
        String first = items("?limit=3")
                .andExpect(status().isOk())
                .andExpect(header().string("X-Catalog-Version", "8e47df3"))
                .andExpect(jsonPath("$.data.items[*].id").value(contains(1, 2, 10)))
                .andExpect(jsonPath("$.data.items[0].compareUnit").value("1포기"))
                .andExpect(jsonPath("$.data.items[0].productCount").value(0))
                .andExpect(jsonPath("$.data.nextCursor").isString())
                .andReturn()
                .getResponse()
                .getContentAsString();
        String cursor = JsonPath.read(first, "$.data.nextCursor");

        items("?limit=3&cursor=" + cursor)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[*].id").value(contains(11)))
                .andExpect(jsonPath("$.data.items[0].productCount").value(1))
                .andExpect(jsonPath("$.data.nextCursor").value(nullValue()));
    }

    @Test
    void filtersByCategory() throws Exception {
        items("?categoryId=6")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[*].id").value(contains(10, 11)))
                .andExpect(jsonPath("$.data.items[0].judgeSource").value("CHAMGAGYEOK"));
    }

    @Test
    void limitOutOfRangeIsValidationError() throws Exception {
        items("?limit=0")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ERR_VALIDATION"))
                .andExpect(jsonPath("$.errors[0].field").value("limit"));
        items("?limit=301").andExpect(status().isBadRequest());
    }

    @Test
    void brokenCursorIsValidationError() throws Exception {
        items("?cursor=not-a-cursor")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ERR_VALIDATION"));
    }

    private ResultActions items(String query) throws Exception {
        return mockMvc.perform(get("/api/v1/items" + query).header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }

    private String issueGuestToken() throws Exception {
        String responseBody = mockMvc.perform(post("/api/v1/auth/guest")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"deviceId\": \"" + UUID.randomUUID() + "\"}"))
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(responseBody, "$.data.guestToken");
    }
}
