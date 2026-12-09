package com.ganeum.catalog.controller;

import static com.ganeum.global.jooq.Tables.CATALOG_IMPORT;
import static com.ganeum.global.jooq.Tables.CATEGORY;
import static com.ganeum.global.jooq.Tables.ITEM;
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
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;

class CategoryApiTest extends IntegrationTestSupport {

    @Test
    void returnsActiveCategoriesInChipOrderWithActiveItemCount() throws Exception {
        // 칩 순서를 id와 다르게 두고, 사용 중지한 카테고리와 품목을 하나씩 섞는다.
        dslContext
                .insertInto(
                        CATEGORY,
                        CATEGORY.ID,
                        CATEGORY.NAME,
                        CATEGORY.CHIP_ORDER,
                        CATEGORY.JUDGE_SOURCE,
                        CATEGORY.RETIRED)
                .values(1L, "채소", 2, "KAMIS", false)
                .values(6L, "가공식품", 1, "CHAMGAGYEOK", false)
                .values(9L, "옛 카테고리", 3, "KAMIS", true)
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
                        ITEM.RETIRED)
                .values(1L, 1L, "배추", "배추", "KAMIS", BigDecimal.ONE, "EA", "1포기", false)
                .values(2L, 1L, "무", "무", "KAMIS", BigDecimal.ONE, "EA", "1개", false)
                .values(3L, 1L, "옛 품목", "옛 품목", "KAMIS", BigDecimal.ONE, "EA", "1개", true)
                .execute();
        dslContext
                .insertInto(
                        CATALOG_IMPORT,
                        CATALOG_IMPORT.VERSION,
                        CATALOG_IMPORT.ITEM_COUNT,
                        CATALOG_IMPORT.PRODUCT_COUNT,
                        CATALOG_IMPORT.IMPORTED_AT)
                .values("8e47df3", 2, 0, LocalDateTime.of(2026, 12, 1, 0, 0))
                .execute();

        mockMvc.perform(get("/api/v1/categories").header(HttpHeaders.AUTHORIZATION, "Bearer " + issueGuestToken()))
                .andExpect(status().isOk())
                .andExpect(header().string("X-Catalog-Version", "8e47df3"))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.items.length()").value(2))
                .andExpect(jsonPath("$.data.items[0].name").value("가공식품"))
                .andExpect(jsonPath("$.data.items[0].order").value(1))
                .andExpect(jsonPath("$.data.items[0].itemCount").value(0))
                .andExpect(jsonPath("$.data.items[1].name").value("채소"))
                .andExpect(jsonPath("$.data.items[1].itemCount").value(2));
    }

    @Test
    void requestWithoutTokenIsUnauthenticated() throws Exception {
        mockMvc.perform(get("/api/v1/categories"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("ERR_UNAUTHENTICATED"));
    }

    @Test
    void catalogNotLoadedIsServiceUnavailable() throws Exception {
        mockMvc.perform(get("/api/v1/categories").header(HttpHeaders.AUTHORIZATION, "Bearer " + issueGuestToken()))
                .andExpect(status().isServiceUnavailable())
                .andExpect(header().doesNotExist("X-Catalog-Version"))
                .andExpect(jsonPath("$.code").value("ERR_DATA_UNAVAILABLE"));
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
