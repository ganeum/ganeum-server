package com.ganeum.catalog.controller;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.IntegrationTestSupport;
import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;

class CategoryApiTest extends IntegrationTestSupport {

    @Autowired
    JdbcClient jdbcClient;

    @Test
    void returnsActiveCategoriesInChipOrderWithActiveItemCount() throws Exception {
        // 칩 순서를 id와 다르게 두고, 사용 중지한 카테고리·품목을 하나씩 섞는다.
        jdbcClient.sql("""
                        insert into category (id, name, chip_order, judge_source, retired) values
                          (1, '채소', 2, 'KAMIS', false),
                          (6, '가공식품', 1, 'CHAMGAGYEOK', false),
                          (9, '옛 카테고리', 3, 'KAMIS', true)
                        """).update();
        jdbcClient.sql("""
                        insert into item (id, category_id, source_name, display_name, judge_source, compare_amount,
                          compare_unit, compare_label, retired) values
                          (1, 1, '배추', '배추', 'KAMIS', 1, 'EA', '1포기', false),
                          (2, 1, '무', '무', 'KAMIS', 1, 'EA', '1개', false),
                          (3, 1, '옛 품목', '옛 품목', 'KAMIS', 1, 'EA', '1개', true)
                        """).update();
        jdbcClient
                .sql("insert into catalog_import (version, item_count, product_count, imported_at)"
                        + " values ('8e47df3', 2, 0, now(3))")
                .update();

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
