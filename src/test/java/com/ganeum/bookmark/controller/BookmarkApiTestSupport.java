package com.ganeum.bookmark.controller;

import static com.ganeum.global.jooq.Tables.CATEGORY;
import static com.ganeum.global.jooq.Tables.ITEM;
import static com.ganeum.global.jooq.Tables.PRODUCT;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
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
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

abstract class BookmarkApiTestSupport extends IntegrationTestSupport {

    static final String ITEMS = "/api/v1/bookmarks/items";
    static final String PRODUCTS = "/api/v1/bookmarks/products";

    static final long LIVESTOCK_ID = 5L;
    static final long PROCESSED_FOOD_ID = 6L;

    static final long EGG_ID = 50L;
    static final long RAMEN_ID = 115L;
    static final long RETIRED_ITEM_ID = 3L;

    static final long SHIN_RAMEN_ID = 79L;
    static final long GRADED_EGG_ID = 584L;
    static final long RETIRED_PRODUCT_ID = 80L;

    static final long MISSING_ID = 999L;

    static final String EGG_30 = itemBookmark(EGG_ID, 30, "EA");
    static final String EGG_10 = itemBookmark(EGG_ID, 10, "EA");
    static final String RAMEN_5 = itemBookmark(RAMEN_ID, 5, "EA");
    static final String SHIN_RAMEN = productBookmark(SHIN_RAMEN_ID);
    static final String SHIN_RAMEN_PAIR = productBookmark(SHIN_RAMEN_ID, 2);
    static final String GRADED_EGG = productBookmark(GRADED_EGG_ID);

    private static final LocalDateTime CREATED_AT = LocalDateTime.of(2026, 12, 1, 0, 0);

    String token;

    @BeforeEach
    void setUpCatalogAndToken() throws Exception {
        dslContext
                .insertInto(CATEGORY, CATEGORY.ID, CATEGORY.NAME, CATEGORY.CHIP_ORDER, CATEGORY.JUDGE_SOURCE)
                .values(LIVESTOCK_ID, "축산물", 5, "KAMIS")
                .values(PROCESSED_FOOD_ID, "가공식품", 6, "CHAMGAGYEOK")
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
                .values(EGG_ID, LIVESTOCK_ID, "계란", "계란", "KAMIS", BigDecimal.valueOf(30), "EA", "30구", "계란", false)
                .values(RAMEN_ID, PROCESSED_FOOD_ID, "라면", "라면", "CHAMGAGYEOK", BigDecimal.ONE, "EA", "개", "라면", false)
                .values(
                        RETIRED_ITEM_ID,
                        PROCESSED_FOOD_ID,
                        "옛 품목",
                        "옛 품목",
                        "CHAMGAGYEOK",
                        BigDecimal.ONE,
                        "EA",
                        "개",
                        null,
                        true)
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
                .values(
                        SHIN_RAMEN_ID,
                        RAMEN_ID,
                        "CATALOG",
                        "신라면(5개입)",
                        "신라면",
                        "5개",
                        BigDecimal.valueOf(5),
                        "EA",
                        false,
                        CREATED_AT)
                .values(
                        GRADED_EGG_ID,
                        EGG_ID,
                        "CATALOG",
                        "계란 등급란 10구",
                        "계란등급란10구",
                        "10구",
                        null,
                        null,
                        false,
                        CREATED_AT)
                .values(
                        RETIRED_PRODUCT_ID,
                        RAMEN_ID,
                        "CATALOG",
                        "옛 라면",
                        "옛라면",
                        "5개",
                        BigDecimal.valueOf(5),
                        "EA",
                        true,
                        CREATED_AT)
                .execute();
        token = issueGuestToken();
    }

    // 요청 DTO로 만들지 않는다. DTO 필드 이름이 바뀌면 테스트가 실패해야 한다.
    static String itemBookmark(long itemId, int amount, String unit) {
        return """
                {"itemId": %d, "size": {"amount": %d, "unit": "%s"}}
                """.formatted(itemId, amount, unit);
    }

    static String productBookmark(long productId) {
        return """
                {"productId": %d}
                """.formatted(productId);
    }

    static String productBookmark(long productId, int quantity) {
        return """
                {"productId": %d, "quantity": %d}
                """.formatted(productId, quantity);
    }

    ResultActions addItem(String accessToken, String requestBody) throws Exception {
        return send(
                accessToken, post(ITEMS).contentType(MediaType.APPLICATION_JSON).content(requestBody));
    }

    ResultActions addProduct(String accessToken, String requestBody) throws Exception {
        return send(
                accessToken,
                post(PRODUCTS).contentType(MediaType.APPLICATION_JSON).content(requestBody));
    }

    int addItemAndGetId(String requestBody) throws Exception {
        return read(addItem(token, requestBody).andExpect(status().isCreated()), "$.data.id");
    }

    int addProductAndGetId(String requestBody) throws Exception {
        return read(addProduct(token, requestBody).andExpect(status().isCreated()), "$.data.id");
    }

    ResultActions listBookmarks(String accessToken, String path) throws Exception {
        return send(accessToken, get(path));
    }

    List<String> labels(String accessToken, String path) throws Exception {
        return read(listBookmarks(accessToken, path), "$.data.items[*].label");
    }

    ResultActions deleteBookmark(String accessToken, String bookmarkPath) throws Exception {
        return send(accessToken, delete(bookmarkPath));
    }

    ResultActions send(String accessToken, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken));
    }

    List<MockHttpServletResponse> sendAtTheSameTime(int requestCount, Callable<ResultActions> request)
            throws Exception {
        CountDownLatch start = new CountDownLatch(1);
        List<Future<MockHttpServletResponse>> pendingResponses = new ArrayList<>();
        try (ExecutorService executor = Executors.newFixedThreadPool(requestCount)) {
            for (int i = 0; i < requestCount; i++) {
                pendingResponses.add(executor.submit(() -> {
                    start.await();
                    return request.call().andReturn().getResponse();
                }));
            }
            start.countDown();
        }
        List<MockHttpServletResponse> responses = new ArrayList<>();
        for (Future<MockHttpServletResponse> pendingResponse : pendingResponses) {
            responses.add(pendingResponse.get());
        }
        return responses;
    }

    static <T> T read(ResultActions response, String jsonPath) throws Exception {
        return JsonPath.read(response.andReturn().getResponse().getContentAsString(), jsonPath);
    }
}
