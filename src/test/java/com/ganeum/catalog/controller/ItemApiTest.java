package com.ganeum.catalog.controller;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.IntegrationTestSupport;
import com.jayway.jsonpath.JsonPath;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.test.web.servlet.ResultActions;

class ItemApiTest extends IntegrationTestSupport {

    @Autowired
    JdbcClient jdbcClient;

    String token;

    // 채소 품목 3개(그중 3번은 사용 중지)와 가공식품 품목 2개. 라면(11번)에만 상품 2개(그중 하나는 사용 중지)가 있다.
    @BeforeEach
    void setUpCatalog() throws Exception {
        jdbcClient.sql("""
                        insert into category (id, name, chip_order, judge_source) values
                          (1, '채소', 1, 'KAMIS'), (6, '가공식품', 6, 'CHAMGAGYEOK')
                        """).update();
        jdbcClient.sql("""
                        insert into item (id, category_id, source_name, display_name, judge_source, compare_amount,
                          compare_unit, compare_label, standard_pack, icon_key, retired) values
                          (1, 1, '배추', '배추', 'KAMIS', 1, 'EA', '1포기', '1포기', '배추', false),
                          (2, 1, '무', '무', 'KAMIS', 1, 'EA', '1개', '1개', '무', false),
                          (3, 1, '옛 품목', '옛 품목', 'KAMIS', 1, 'EA', '1개', null, null, true),
                          (10, 6, '간장', '간장', 'CHAMGAGYEOK', 100, 'ML', '100ml', null, '간장', false),
                          (11, 6, '라면', '라면', 'CHAMGAGYEOK', 1, 'EA', '개', null, '라면', false)
                        """).update();
        jdbcClient.sql("""
                        insert into product (id, item_id, origin, name, clean_name, spec_label, retired, created_at)
                        values (79, 11, 'CATALOG', '신라면(5개입)', '신라면', '5개', false, now(3)),
                               (80, 11, 'CATALOG', '옛 라면', '옛라면', '5개', true, now(3))
                        """).update();
        jdbcClient
                .sql("insert into catalog_import (version, item_count, product_count, imported_at)"
                        + " values ('8e47df3', 4, 1, now(3))")
                .update();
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
