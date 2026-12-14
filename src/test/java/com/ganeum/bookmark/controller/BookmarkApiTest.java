package com.ganeum.bookmark.controller;

import static com.ganeum.global.jooq.Tables.BOOKMARK_ITEM;
import static com.ganeum.global.jooq.Tables.BOOKMARK_PRODUCT;
import static com.ganeum.global.jooq.Tables.CATEGORY;
import static com.ganeum.global.jooq.Tables.ITEM;
import static com.ganeum.global.jooq.Tables.PRODUCT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.IntegrationTestSupport;
import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.ResultActions;

class BookmarkApiTest extends IntegrationTestSupport {

    private static final LocalDateTime CREATED_AT = LocalDateTime.of(2026, 12, 1, 0, 0);
    private static final String EGG_30 = "{\"itemId\": 50, \"size\": {\"amount\": 30, \"unit\": \"EA\"}}";

    String token;

    @BeforeEach
    void setUpCatalog() throws Exception {
        dslContext
                .insertInto(CATEGORY, CATEGORY.ID, CATEGORY.NAME, CATEGORY.CHIP_ORDER, CATEGORY.JUDGE_SOURCE)
                .values(5L, "축산물", 5, "KAMIS")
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
                        ITEM.ICON_KEY,
                        ITEM.RETIRED)
                .values(50L, 5L, "계란", "계란", "KAMIS", BigDecimal.valueOf(30), "EA", "30구", "계란", false)
                .values(115L, 6L, "라면", "라면", "CHAMGAGYEOK", BigDecimal.ONE, "EA", "개", "라면", false)
                .values(3L, 6L, "옛 품목", "옛 품목", "CHAMGAGYEOK", BigDecimal.ONE, "EA", "개", null, true)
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
                        PRODUCT.AMOUNT,
                        PRODUCT.AMOUNT_UNIT,
                        PRODUCT.RETIRED,
                        PRODUCT.CREATED_AT)
                .values(79L, 115L, "CATALOG", "신라면(5개입)", "신라면", "5개", BigDecimal.valueOf(5), "EA", false, CREATED_AT)
                .values(584L, 50L, "CATALOG", "계란 등급란 10구", "계란등급란10구", "10구", null, null, false, CREATED_AT)
                .values(80L, 115L, "CATALOG", "옛 라면", "옛라면", "5개", BigDecimal.valueOf(5), "EA", true, CREATED_AT)
                .execute();
        token = issueGuestToken();
    }

    @Test
    void sameItemBookmarkIsCreatedOnceThenReturnedWith200() throws Exception {
        MockHttpServletResponse created = addItem(token, EGG_30)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.type").value("ITEM"))
                .andExpect(jsonPath("$.data.label").value("계란 30구"))
                .andExpect(jsonPath("$.data.item.id").value(50))
                .andExpect(jsonPath("$.data.item.name").value("계란"))
                .andExpect(jsonPath("$.data.item.iconKey").value("계란"))
                .andExpect(jsonPath("$.data.product").value(nullValue()))
                .andExpect(jsonPath("$.data.size.amount").value(30))
                .andExpect(jsonPath("$.data.size.unit").value("EA"))
                .andExpect(jsonPath("$.data.quantity").value(1))
                .andExpect(jsonPath("$.data.retired").value(false))
                .andExpect(jsonPath("$.data.createdAt").value(endsWith("+09:00")))
                .andReturn()
                .getResponse();
        int id = JsonPath.read(created.getContentAsString(), "$.data.id");
        String createdAt = JsonPath.read(created.getContentAsString(), "$.data.createdAt");
        assertThat(created.getHeader(HttpHeaders.LOCATION)).endsWith("/api/v1/bookmarks/items/" + id);

        addItem(token, "{\"itemId\": 50, \"size\": {\"amount\": 30.00, \"unit\": \"EA\"}, \"quantity\": 1}")
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(HttpHeaders.LOCATION))
                .andExpect(jsonPath("$.data.id").value(id))
                .andExpect(jsonPath("$.data.createdAt").value(createdAt));

        assertThat(dslContext.fetchCount(BOOKMARK_ITEM)).isEqualTo(1);
    }

    @Test
    void productBookmarkUsesProductSize() throws Exception {
        MockHttpServletResponse created = addProduct(token, "{\"productId\": 79}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.type").value("PRODUCT"))
                .andExpect(jsonPath("$.data.label").value("신라면(5개입)"))
                .andExpect(jsonPath("$.data.item.id").value(115))
                .andExpect(jsonPath("$.data.item.name").value("라면"))
                .andExpect(jsonPath("$.data.product.id").value(79))
                .andExpect(jsonPath("$.data.product.name").value("신라면(5개입)"))
                .andExpect(jsonPath("$.data.size.amount").value(5))
                .andExpect(jsonPath("$.data.size.unit").value("EA"))
                .andReturn()
                .getResponse();
        int id = JsonPath.read(created.getContentAsString(), "$.data.id");
        assertThat(created.getHeader(HttpHeaders.LOCATION)).endsWith("/api/v1/bookmarks/products/" + id);

        addProduct(token, "{\"productId\": 79, \"quantity\": 1}")
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(id));
        addProduct(token, "{\"productId\": 79, \"quantity\": 2}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.label").value("신라면(5개입) × 2"))
                .andExpect(jsonPath("$.data.quantity").value(2));
        addProduct(token, "{\"productId\": 584}")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.size").value(nullValue()));

        assertThat(dslContext.fetchCount(BOOKMARK_PRODUCT)).isEqualTo(3);
    }

    @Test
    void anotherAccountGetsItsOwnBookmark() throws Exception {
        addItem(token, EGG_30).andExpect(status().isCreated());

        addItem(issueGuestToken(), EGG_30).andExpect(status().isCreated());

        assertThat(dslContext.fetchCount(BOOKMARK_ITEM)).isEqualTo(2);
    }

    @Test
    void missingOrRetiredTargetIsNotFound() throws Exception {
        addItem(token, "{\"itemId\": 999, \"size\": {\"amount\": 1, \"unit\": \"EA\"}}")
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ERR_NOT_FOUND"));
        addItem(token, "{\"itemId\": 3, \"size\": {\"amount\": 1, \"unit\": \"EA\"}}")
                .andExpect(status().isNotFound());
        addProduct(token, "{\"productId\": 999}").andExpect(status().isNotFound());
        addProduct(token, "{\"productId\": 80}").andExpect(status().isNotFound());
    }

    @Test
    void invalidInputIsValidationErrorOnThatField() throws Exception {
        expectInvalid("{\"itemId\": 50, \"size\": {\"amount\": 30, \"unit\": \"BOX\"}}", "size.unit");
        expectInvalid("{\"itemId\": 50, \"size\": {\"amount\": 0, \"unit\": \"EA\"}}", "size.amount");
        expectInvalid("{\"itemId\": 50, \"size\": {\"amount\": 1.234, \"unit\": \"KG\"}}", "size.amount");
        expectInvalid("{\"itemId\": 50}", "size");
        expectInvalid("{\"size\": {\"amount\": 30, \"unit\": \"EA\"}}", "itemId");
        expectInvalid("{\"itemId\": 50, \"size\": {\"amount\": 30, \"unit\": \"EA\"}, \"quantity\": 0}", "quantity");

        assertThat(dslContext.fetchCount(BOOKMARK_ITEM)).isZero();
    }

    @Test
    void concurrentSameRequestsCreateOneRow() throws Exception {
        int requestCount = 8;
        CountDownLatch start = new CountDownLatch(1);
        List<Future<MockHttpServletResponse>> responses = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(requestCount)) {
            Callable<MockHttpServletResponse> request = () -> {
                start.await();
                return addItem(token, EGG_30).andReturn().getResponse();
            };
            for (int i = 0; i < requestCount; i++) {
                responses.add(executor.submit(request));
            }
            start.countDown();

            List<Integer> statuses = new ArrayList<>();
            List<Integer> ids = new ArrayList<>();
            for (Future<MockHttpServletResponse> response : responses) {
                MockHttpServletResponse result = response.get();
                statuses.add(result.getStatus());
                ids.add(JsonPath.read(result.getContentAsString(), "$.data.id"));
            }
            assertThat(statuses).containsOnlyOnce(201).containsOnly(201, 200);
            assertThat(ids).containsOnly(ids.getFirst());
        }
        assertThat(dslContext.fetchCount(BOOKMARK_ITEM)).isEqualTo(1);
    }

    private void expectInvalid(String requestBody, String field) throws Exception {
        addItem(token, requestBody)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ERR_VALIDATION"))
                .andExpect(jsonPath("$.errors[0].field").value(field));
    }

    private ResultActions addItem(String accessToken, String requestBody) throws Exception {
        return mockMvc.perform(post("/api/v1/bookmarks/items")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody));
    }

    private ResultActions addProduct(String accessToken, String requestBody) throws Exception {
        return mockMvc.perform(post("/api/v1/bookmarks/products")
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody));
    }
}
