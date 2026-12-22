package com.ganeum.bookmark.controller;

import static com.ganeum.global.jooq.Tables.BOOKMARK_ITEM;
import static com.ganeum.global.jooq.Tables.BOOKMARK_PRODUCT;
import static com.ganeum.global.jooq.Tables.CATEGORY;
import static com.ganeum.global.jooq.Tables.ITEM;
import static com.ganeum.global.jooq.Tables.PRODUCT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.IntegrationTestSupport;
import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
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
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class BookmarkApiTest extends IntegrationTestSupport {

    private static final LocalDateTime CREATED_AT = LocalDateTime.of(2026, 12, 1, 0, 0);
    private static final String EGG_30 = "{\"itemId\": 50, \"size\": {\"amount\": 30, \"unit\": \"EA\"}}";
    private static final String EGG_10 = "{\"itemId\": 50, \"size\": {\"amount\": 10, \"unit\": \"EA\"}}";
    private static final String RAMEN_5 = "{\"itemId\": 115, \"size\": {\"amount\": 5, \"unit\": \"EA\"}}";
    private static final String SHIN_RAMEN = "{\"productId\": 79}";
    private static final String GRADED_EGG = "{\"productId\": 584}";
    private static final String ITEMS = "/api/v1/bookmarks/items";
    private static final String PRODUCTS = "/api/v1/bookmarks/products";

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

    @Test
    void itemListHasOnlyItemBookmarksNewestFirst() throws Exception {
        int egg = addItemId(EGG_30);
        int ramen = addItemId(RAMEN_5);
        addProductId("{\"productId\": 79}");

        listBookmarks(token, ITEMS)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[*].id").value(contains(ramen, egg)))
                .andExpect(jsonPath("$.data.items[*].type").value(contains("ITEM", "ITEM")))
                .andExpect(jsonPath("$.data.items[0].label").value("라면 5개"))
                .andExpect(jsonPath("$.data.items[1].label").value("계란 30구"))
                .andExpect(jsonPath("$.data.items[1].item.id").value(50))
                .andExpect(jsonPath("$.data.items[1].item.iconKey").value("계란"))
                .andExpect(jsonPath("$.data.items[1].product").value(nullValue()))
                .andExpect(jsonPath("$.data.items[1].size.amount").value(30))
                .andExpect(jsonPath("$.data.items[1].size.unit").value("EA"))
                .andExpect(jsonPath("$.data.items[1].quantity").value(1))
                .andExpect(jsonPath("$.data.items[1].retired").value(false))
                .andExpect(jsonPath("$.data.nextCursor").value(nullValue()));
    }

    @Test
    void productListHasOnlyProductBookmarksNewestFirst() throws Exception {
        int ramenPair = addProductId("{\"productId\": 79, \"quantity\": 2}");
        int egg = addProductId("{\"productId\": 584}");
        addItemId(EGG_30);

        listBookmarks(token, PRODUCTS)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[*].id").value(contains(egg, ramenPair)))
                .andExpect(jsonPath("$.data.items[*].type").value(contains("PRODUCT", "PRODUCT")))
                .andExpect(jsonPath("$.data.items[0].label").value("계란 등급란 10구"))
                .andExpect(jsonPath("$.data.items[0].size").value(nullValue()))
                .andExpect(jsonPath("$.data.items[1].label").value("신라면(5개입) × 2"))
                .andExpect(jsonPath("$.data.items[1].item.id").value(115))
                .andExpect(jsonPath("$.data.items[1].item.name").value("라면"))
                .andExpect(jsonPath("$.data.items[1].product.id").value(79))
                .andExpect(jsonPath("$.data.items[1].product.name").value("신라면(5개입)"))
                .andExpect(jsonPath("$.data.items[1].size.amount").value(5))
                .andExpect(jsonPath("$.data.items[1].quantity").value(2))
                .andExpect(jsonPath("$.data.nextCursor").value(nullValue()));
    }

    @Test
    void listedCreatedAtMatchesTheAddResponse() throws Exception {
        String itemCreatedAt = createdAtOf(addItem(token, EGG_30), "$.data.createdAt");
        String productCreatedAt = createdAtOf(addProduct(token, "{\"productId\": 79}"), "$.data.createdAt");

        assertThat(createdAtOf(listBookmarks(token, ITEMS), "$.data.items[0].createdAt"))
                .isEqualTo(itemCreatedAt);
        assertThat(createdAtOf(listBookmarks(token, PRODUCTS), "$.data.items[0].createdAt"))
                .isEqualTo(productCreatedAt);
    }

    @Test
    void pagingNeitherSkipsNorRepeats() throws Exception {
        List<Integer> items = List.of(addItemId(EGG_30), addItemId(EGG_10), addItemId(RAMEN_5));
        List<Integer> products = List.of(
                addProductId("{\"productId\": 79}"),
                addProductId("{\"productId\": 79, \"quantity\": 2}"),
                addProductId("{\"productId\": 584}"));

        for (int limit : new int[] {1, 2, 3, 100}) {
            assertThat(listAllPages(ITEMS, limit)).as("limit %d", limit).isEqualTo(items.reversed());
            assertThat(listAllPages(PRODUCTS, limit)).as("limit %d", limit).isEqualTo(products.reversed());
        }
    }

    @Test
    void retiredTargetsStayInTheListMarkedRetired() throws Exception {
        addItemId(EGG_30);
        addItemId(RAMEN_5);
        addProductId("{\"productId\": 79}");
        addProductId("{\"productId\": 584}");

        dslContext
                .update(PRODUCT)
                .set(PRODUCT.RETIRED, true)
                .where(PRODUCT.ID.eq(79L))
                .execute();
        assertThat(retiredByLabel())
                .containsExactlyInAnyOrderEntriesOf(
                        Map.of("계란 30구", false, "라면 5개", false, "신라면(5개입)", true, "계란 등급란 10구", false));

        dslContext.update(ITEM).set(ITEM.RETIRED, true).where(ITEM.ID.eq(50L)).execute();
        assertThat(retiredByLabel())
                .containsExactlyInAnyOrderEntriesOf(
                        Map.of("계란 30구", true, "라면 5개", false, "신라면(5개입)", true, "계란 등급란 10구", true));

        dslContext
                .update(CATEGORY)
                .set(CATEGORY.RETIRED, true)
                .where(CATEGORY.ID.eq(6L))
                .execute();
        assertThat(retiredByLabel())
                .containsExactlyInAnyOrderEntriesOf(
                        Map.of("계란 30구", true, "라면 5개", true, "신라면(5개입)", true, "계란 등급란 10구", true));
    }

    @Test
    void otherAccountDoesNotSeeMyBookmarks() throws Exception {
        String otherToken = issueGuestToken();

        addItem(token, EGG_30);
        addItem(otherToken, RAMEN_5);
        addProduct(token, SHIN_RAMEN);
        addProduct(otherToken, GRADED_EGG);

        assertThat(labels(token, ITEMS)).containsExactly("계란 30구");
        assertThat(labels(otherToken, ITEMS)).containsExactly("라면 5개");
        assertThat(labels(token, PRODUCTS)).containsExactly("신라면(5개입)");
        assertThat(labels(otherToken, PRODUCTS)).containsExactly("계란 등급란 10구");
    }

    @Test
    void emptyListHasNoNextCursor() throws Exception {
        for (String path : List.of(ITEMS, PRODUCTS)) {
            listBookmarks(token, path)
                    .andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.items").isEmpty())
                    .andExpect(jsonPath("$.data.nextCursor").value(nullValue()));
        }
    }

    @Test
    void brokenCursorOrLimitIsValidationError() throws Exception {
        for (String path : List.of(ITEMS, PRODUCTS)) {
            mockMvc.perform(withToken(get(path).param("cursor", "not-a-cursor")))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("ERR_VALIDATION"));
            for (String limit : List.of("0", "101")) {
                mockMvc.perform(withToken(get(path).param("limit", limit)))
                        .andExpect(status().isBadRequest())
                        .andExpect(jsonPath("$.code").value("ERR_VALIDATION"))
                        .andExpect(jsonPath("$.errors[0].field").value("limit"));
            }
        }
    }

    @Test
    void deleteRemovesOnlyThatBookmark() throws Exception {
        int egg = addItemId(EGG_30);
        int ramen = addItemId(RAMEN_5);
        int ramenProduct = addProductId("{\"productId\": 79}");

        mockMvc.perform(withToken(delete("/api/v1/bookmarks/items/" + egg)))
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));
        mockMvc.perform(withToken(delete("/api/v1/bookmarks/products/" + ramenProduct)))
                .andExpect(status().isNoContent());

        listBookmarks(token, ITEMS).andExpect(jsonPath("$.data.items[*].id").value(contains(ramen)));
        listBookmarks(token, PRODUCTS).andExpect(jsonPath("$.data.items").isEmpty());
        mockMvc.perform(withToken(delete("/api/v1/bookmarks/items/" + egg)))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ERR_NOT_FOUND"));
    }

    @Test
    void otherAccountCannotDeleteMyBookmarks() throws Exception {
        String otherToken = issueGuestToken();
        List<String> myBookmarkPaths =
                List.of(ITEMS + "/" + addItemId(EGG_30), PRODUCTS + "/" + addProductId(SHIN_RAMEN));

        for (String bookmarkPath : myBookmarkPaths) {
            mockMvc.perform(delete(bookmarkPath).header(HttpHeaders.AUTHORIZATION, "Bearer " + otherToken))
                    .andExpect(status().isForbidden())
                    .andExpect(jsonPath("$.code").value("ERR_FORBIDDEN"));
        }

        assertThat(labels(token, ITEMS)).containsExactly("계란 30구");
        assertThat(labels(token, PRODUCTS)).containsExactly("신라면(5개입)");
    }

    @Test
    void concurrentDeletesOfTheSameBookmarkNeverFail() throws Exception {
        List<String> bookmarkPaths =
                List.of(ITEMS + "/" + addItemId(EGG_30), PRODUCTS + "/" + addProductId("{\"productId\": 79}"));

        for (String bookmarkPath : bookmarkPaths) {
            int callers = 8;
            CountDownLatch start = new CountDownLatch(1);
            try (ExecutorService executor = Executors.newFixedThreadPool(callers)) {
                List<Future<Integer>> statuses = new ArrayList<>();
                for (int i = 0; i < callers; i++) {
                    statuses.add(executor.submit(() -> {
                        start.await();
                        return mockMvc.perform(withToken(delete(bookmarkPath)))
                                .andReturn()
                                .getResponse()
                                .getStatus();
                    }));
                }
                start.countDown();
                List<Integer> receivedStatuses = new ArrayList<>();
                for (Future<Integer> status : statuses) {
                    receivedStatuses.add(status.get());
                }
                assertThat(receivedStatuses).contains(204).isSubsetOf(204, 404);
            }
        }
        assertThat(dslContext.fetchCount(BOOKMARK_ITEM)).isZero();
        assertThat(dslContext.fetchCount(BOOKMARK_PRODUCT)).isZero();
    }

    @Test
    void deleteLooksUpTheIdInThePathsOwnTable() throws Exception {
        int ramenProduct = addProductId("{\"productId\": 79}");

        mockMvc.perform(withToken(delete("/api/v1/bookmarks/items/" + ramenProduct)))
                .andExpect(status().isNotFound());
        mockMvc.perform(withToken(delete("/api/v1/bookmarks/products/" + (ramenProduct + 1))))
                .andExpect(status().isNotFound());
        mockMvc.perform(withToken(delete("/api/v1/bookmarks/products/abc")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ERR_VALIDATION"));

        assertThat(dslContext.fetchCount(BOOKMARK_PRODUCT)).isEqualTo(1);
    }

    private List<String> labels(String accessToken, String path) throws Exception {
        String responseBody =
                listBookmarks(accessToken, path).andReturn().getResponse().getContentAsString();
        return JsonPath.read(responseBody, "$.data.items[*].label");
    }

    private Map<String, Boolean> retiredByLabel() throws Exception {
        Map<String, Boolean> retiredByLabel = new HashMap<>();
        for (String path : List.of(ITEMS, PRODUCTS)) {
            String responseBody =
                    listBookmarks(token, path).andReturn().getResponse().getContentAsString();
            List<String> labels = JsonPath.read(responseBody, "$.data.items[*].label");
            List<Boolean> retired = JsonPath.read(responseBody, "$.data.items[*].retired");
            for (int i = 0; i < labels.size(); i++) {
                retiredByLabel.put(labels.get(i), retired.get(i));
            }
        }
        return retiredByLabel;
    }

    private List<Integer> listAllPages(String path, int limit) throws Exception {
        List<Integer> listedIds = new ArrayList<>();
        String cursor = null;
        for (int requestCount = 0; requestCount < 20; requestCount++) {
            MockHttpServletRequestBuilder request = withToken(get(path).param("limit", String.valueOf(limit)));
            if (cursor != null) {
                request.param("cursor", cursor);
            }
            String responseBody = mockMvc.perform(request)
                    .andExpect(status().isOk())
                    .andReturn()
                    .getResponse()
                    .getContentAsString();
            List<Integer> ids = JsonPath.read(responseBody, "$.data.items[*].id");
            assertThat(ids).hasSizeLessThanOrEqualTo(limit);
            listedIds.addAll(ids);
            cursor = JsonPath.read(responseBody, "$.data.nextCursor");
            if (cursor == null) {
                return listedIds;
            }
        }
        return fail("nextCursor가 20번 요청해도 끝나지 않는다");
    }

    private static String createdAtOf(ResultActions response, String path) throws Exception {
        return JsonPath.read(response.andReturn().getResponse().getContentAsString(), path);
    }

    private int addItemId(String requestBody) throws Exception {
        String responseBody = addItem(token, requestBody)
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(responseBody, "$.data.id");
    }

    private int addProductId(String requestBody) throws Exception {
        String responseBody = addProduct(token, requestBody)
                .andExpect(status().isCreated())
                .andReturn()
                .getResponse()
                .getContentAsString();
        return JsonPath.read(responseBody, "$.data.id");
    }

    private ResultActions listBookmarks(String accessToken, String path) throws Exception {
        return mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + accessToken));
    }

    private MockHttpServletRequestBuilder withToken(MockHttpServletRequestBuilder request) {
        return request.header(HttpHeaders.AUTHORIZATION, "Bearer " + token);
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
