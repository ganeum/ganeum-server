package com.ganeum.bookmark.controller;

import static com.ganeum.global.jooq.Tables.CATEGORY;
import static com.ganeum.global.jooq.Tables.ITEM;
import static com.ganeum.global.jooq.Tables.PRODUCT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.fail;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@DisplayName("북마크 목록 API")
class BookmarkListApiTest extends BookmarkApiTestSupport {

    @Test
    @DisplayName("품목 목록에는 품목 북마크만 최신순으로 나온다")
    void itemListHasOnlyItemBookmarksNewestFirst() throws Exception {
        // given
        int egg = addItemAndGetId(EGG_30);
        int ramen = addItemAndGetId(RAMEN_5);
        addProductAndGetId(SHIN_RAMEN);

        // when
        ResultActions response = listBookmarks(token, ITEMS);

        // then
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[*].id").value(contains(ramen, egg)))
                .andExpect(jsonPath("$.data.items[*].type").value(contains("ITEM", "ITEM")))
                .andExpect(jsonPath("$.data.items[0].label").value("라면 5개"))
                .andExpect(jsonPath("$.data.items[1].label").value("계란 30구"))
                .andExpect(jsonPath("$.data.items[1].item.id").value(EGG_ID))
                .andExpect(jsonPath("$.data.items[1].item.iconKey").value("계란"))
                .andExpect(jsonPath("$.data.items[1].product").value(nullValue()))
                .andExpect(jsonPath("$.data.items[1].size.amount").value(30))
                .andExpect(jsonPath("$.data.items[1].size.unit").value("EA"))
                .andExpect(jsonPath("$.data.items[1].quantity").value(1))
                .andExpect(jsonPath("$.data.items[1].retired").value(false))
                .andExpect(jsonPath("$.data.nextCursor").value(nullValue()));
    }

    @Test
    @DisplayName("상품 목록에는 상품 북마크만 최신순으로 나온다")
    void productListHasOnlyProductBookmarksNewestFirst() throws Exception {
        // given
        int ramenPair = addProductAndGetId(SHIN_RAMEN_PAIR);
        int egg = addProductAndGetId(GRADED_EGG);
        addItemAndGetId(EGG_30);

        // when
        ResultActions response = listBookmarks(token, PRODUCTS);

        // then
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items[*].id").value(contains(egg, ramenPair)))
                .andExpect(jsonPath("$.data.items[*].type").value(contains("PRODUCT", "PRODUCT")))
                .andExpect(jsonPath("$.data.items[0].label").value("계란 등급란 10구"))
                .andExpect(jsonPath("$.data.items[0].size").value(nullValue()))
                .andExpect(jsonPath("$.data.items[1].label").value("신라면(5개입) × 2"))
                .andExpect(jsonPath("$.data.items[1].item.id").value(RAMEN_ID))
                .andExpect(jsonPath("$.data.items[1].item.name").value("라면"))
                .andExpect(jsonPath("$.data.items[1].product.id").value(SHIN_RAMEN_ID))
                .andExpect(jsonPath("$.data.items[1].product.name").value("신라면(5개입)"))
                .andExpect(jsonPath("$.data.items[1].size.amount").value(5))
                .andExpect(jsonPath("$.data.items[1].quantity").value(2))
                .andExpect(jsonPath("$.data.nextCursor").value(nullValue()));
    }

    @Test
    @DisplayName("목록의 저장 시각은 추가할 때 받은 시각과 같다")
    void listedCreatedAtMatchesTheAddResponse() throws Exception {
        // given
        String itemCreatedAt = read(addItem(token, EGG_30), "$.data.createdAt");
        String productCreatedAt = read(addProduct(token, SHIN_RAMEN), "$.data.createdAt");

        // when
        ResultActions itemList = listBookmarks(token, ITEMS);
        ResultActions productList = listBookmarks(token, PRODUCTS);

        // then
        itemList.andExpect(jsonPath("$.data.items[0].createdAt").value(itemCreatedAt));
        productList.andExpect(jsonPath("$.data.items[0].createdAt").value(productCreatedAt));
    }

    @Test
    @DisplayName("몇 개씩 읽어도 끝까지 넘기면 빠지거나 겹치는 북마크가 없다")
    void pagingNeitherSkipsNorRepeats() throws Exception {
        // given
        List<Integer> items = List.of(addItemAndGetId(EGG_30), addItemAndGetId(EGG_10), addItemAndGetId(RAMEN_5));
        List<Integer> products = List.of(
                addProductAndGetId(SHIN_RAMEN), addProductAndGetId(SHIN_RAMEN_PAIR), addProductAndGetId(GRADED_EGG));

        for (int limit : new int[] {1, 2, 3, 100}) {
            // when
            List<Integer> listedItems = listAllPages(ITEMS, limit);
            List<Integer> listedProducts = listAllPages(PRODUCTS, limit);

            // then
            assertThat(listedItems).as("limit %d", limit).isEqualTo(items.reversed());
            assertThat(listedProducts).as("limit %d", limit).isEqualTo(products.reversed());
        }
    }

    @Test
    @DisplayName("상품, 품목, 카테고리가 판매 중지돼도 목록에 남고 판매 중지로 표시된다")
    void retiredTargetsStayInTheListMarkedRetired() throws Exception {
        // given
        addItemAndGetId(EGG_30);
        addItemAndGetId(RAMEN_5);
        addProductAndGetId(SHIN_RAMEN);
        addProductAndGetId(GRADED_EGG);

        // when: 상품을 판매 중지한다
        dslContext
                .update(PRODUCT)
                .set(PRODUCT.RETIRED, true)
                .where(PRODUCT.ID.eq(SHIN_RAMEN_ID))
                .execute();

        // then
        assertThat(retiredByLabel())
                .containsExactlyInAnyOrderEntriesOf(
                        Map.of("계란 30구", false, "라면 5개", false, "신라면(5개입)", true, "계란 등급란 10구", false));

        // when: 품목을 판매 중지한다
        dslContext
                .update(ITEM)
                .set(ITEM.RETIRED, true)
                .where(ITEM.ID.eq(EGG_ID))
                .execute();

        // then
        assertThat(retiredByLabel())
                .containsExactlyInAnyOrderEntriesOf(
                        Map.of("계란 30구", true, "라면 5개", false, "신라면(5개입)", true, "계란 등급란 10구", true));

        // when: 카테고리를 판매 중지한다
        dslContext
                .update(CATEGORY)
                .set(CATEGORY.RETIRED, true)
                .where(CATEGORY.ID.eq(PROCESSED_FOOD_ID))
                .execute();

        // then
        assertThat(retiredByLabel())
                .containsExactlyInAnyOrderEntriesOf(
                        Map.of("계란 30구", true, "라면 5개", true, "신라면(5개입)", true, "계란 등급란 10구", true));
    }

    @Test
    @DisplayName("다른 계정에는 내 북마크가 보이지 않는다")
    void otherAccountDoesNotSeeMyBookmarks() throws Exception {
        // given
        String otherToken = accessTokenService.issueAccessToken(OTHER_MEMBER_ID);
        addItem(token, EGG_30);
        addItem(otherToken, RAMEN_5);
        addProduct(token, SHIN_RAMEN);
        addProduct(otherToken, GRADED_EGG);

        // when
        List<String> myItems = labels(token, ITEMS);
        List<String> otherItems = labels(otherToken, ITEMS);
        List<String> myProducts = labels(token, PRODUCTS);
        List<String> otherProducts = labels(otherToken, PRODUCTS);

        // then
        assertThat(myItems).containsExactly("계란 30구");
        assertThat(otherItems).containsExactly("라면 5개");
        assertThat(myProducts).containsExactly("신라면(5개입)");
        assertThat(otherProducts).containsExactly("계란 등급란 10구");
    }

    @Test
    @DisplayName("북마크가 없으면 빈 목록이고 다음 페이지도 없다")
    void emptyListHasNoNextCursor() throws Exception {
        for (String path : List.of(ITEMS, PRODUCTS)) {
            // when
            ResultActions response = listBookmarks(token, path);

            // then
            response.andExpect(status().isOk())
                    .andExpect(jsonPath("$.data.items").isEmpty())
                    .andExpect(jsonPath("$.data.nextCursor").value(nullValue()));
        }
    }

    @Test
    @DisplayName("잘못된 cursor나 범위를 벗어난 limit은 400이다")
    void brokenCursorOrLimitIsValidationError() throws Exception {
        for (String path : List.of(ITEMS, PRODUCTS)) {
            // when
            ResultActions brokenCursor = send(token, get(path).param("cursor", "not-a-cursor"));
            ResultActions tooSmallLimit = send(token, get(path).param("limit", "0"));
            ResultActions tooLargeLimit = send(token, get(path).param("limit", "101"));

            // then
            brokenCursor
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("ERR_VALIDATION"));
            for (ResultActions limitOutOfRange : List.of(tooSmallLimit, tooLargeLimit)) {
                limitOutOfRange
                        .andExpect(status().isBadRequest())
                        .andExpect(jsonPath("$.code").value("ERR_VALIDATION"))
                        .andExpect(jsonPath("$.errors[0].field").value("limit"));
            }
        }
    }

    private Map<String, Boolean> retiredByLabel() throws Exception {
        Map<String, Boolean> retiredByLabel = new HashMap<>();
        for (String path : List.of(ITEMS, PRODUCTS)) {
            ResultActions response = listBookmarks(token, path);
            List<String> labels = read(response, "$.data.items[*].label");
            List<Boolean> retired = read(response, "$.data.items[*].retired");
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
            MockHttpServletRequestBuilder request = get(path).param("limit", String.valueOf(limit));
            if (cursor != null) {
                request.param("cursor", cursor);
            }
            ResultActions response = send(token, request).andExpect(status().isOk());
            List<Integer> ids = read(response, "$.data.items[*].id");
            assertThat(ids).hasSizeLessThanOrEqualTo(limit);
            listedIds.addAll(ids);
            cursor = read(response, "$.data.nextCursor");
            if (cursor == null) {
                return listedIds;
            }
        }
        return fail("nextCursor가 20번 요청해도 끝나지 않는다");
    }
}
