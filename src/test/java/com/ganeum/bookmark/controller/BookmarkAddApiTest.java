package com.ganeum.bookmark.controller;

import static com.ganeum.global.jooq.Tables.BOOKMARK_ITEM;
import static com.ganeum.global.jooq.Tables.BOOKMARK_PRODUCT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.endsWith;
import static org.hamcrest.Matchers.nullValue;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.jayway.jsonpath.JsonPath;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.HttpHeaders;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.ResultActions;

@DisplayName("북마크 추가 API")
class BookmarkAddApiTest extends BookmarkApiTestSupport {

    @Test
    @DisplayName("같은 품목 북마크는 처음에만 201로 만들고, 다시 보내면 200으로 있던 것을 준다")
    void sameItemBookmarkIsCreatedOnceThenReturnedWith200() throws Exception {
        ResultActions created = addItem(token, EGG_30)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.type").value("ITEM"))
                .andExpect(jsonPath("$.data.label").value("계란 30구"))
                .andExpect(jsonPath("$.data.item.id").value(EGG_ID))
                .andExpect(jsonPath("$.data.item.name").value("계란"))
                .andExpect(jsonPath("$.data.item.iconKey").value("계란"))
                .andExpect(jsonPath("$.data.product").value(nullValue()))
                .andExpect(jsonPath("$.data.size.amount").value(30))
                .andExpect(jsonPath("$.data.size.unit").value("EA"))
                .andExpect(jsonPath("$.data.quantity").value(1))
                .andExpect(jsonPath("$.data.retired").value(false))
                .andExpect(jsonPath("$.data.createdAt").value(endsWith("+09:00")));
        int id = read(created, "$.data.id");
        String createdAt = read(created, "$.data.createdAt");
        created.andExpect(header().string(HttpHeaders.LOCATION, endsWith(ITEMS + "/" + id)));

        String sameBookmarkWrittenDifferently = """
                {"itemId": 50, "size": {"amount": 30.00, "unit": "EA"}, "quantity": 1}
                """;
        addItem(token, sameBookmarkWrittenDifferently)
                .andExpect(status().isOk())
                .andExpect(header().doesNotExist(HttpHeaders.LOCATION))
                .andExpect(jsonPath("$.data.id").value(id))
                .andExpect(jsonPath("$.data.createdAt").value(createdAt));

        assertThat(dslContext.fetchCount(BOOKMARK_ITEM)).isEqualTo(1);
    }

    @Test
    @DisplayName("상품 북마크의 크기는 상품의 용량이고, 묶음 수가 다르면 다른 북마크다")
    void productBookmarkUsesProductSize() throws Exception {
        ResultActions created = addProduct(token, SHIN_RAMEN)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.type").value("PRODUCT"))
                .andExpect(jsonPath("$.data.label").value("신라면(5개입)"))
                .andExpect(jsonPath("$.data.item.id").value(RAMEN_ID))
                .andExpect(jsonPath("$.data.item.name").value("라면"))
                .andExpect(jsonPath("$.data.product.id").value(SHIN_RAMEN_ID))
                .andExpect(jsonPath("$.data.product.name").value("신라면(5개입)"))
                .andExpect(jsonPath("$.data.size.amount").value(5))
                .andExpect(jsonPath("$.data.size.unit").value("EA"));
        int id = read(created, "$.data.id");
        created.andExpect(header().string(HttpHeaders.LOCATION, endsWith(PRODUCTS + "/" + id)));

        addProduct(token, productBookmark(SHIN_RAMEN_ID, 1))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(id));
        addProduct(token, SHIN_RAMEN_PAIR)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.label").value("신라면(5개입) × 2"))
                .andExpect(jsonPath("$.data.quantity").value(2));
        addProduct(token, GRADED_EGG)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.size").value(nullValue()));

        assertThat(dslContext.fetchCount(BOOKMARK_PRODUCT)).isEqualTo(3);
    }

    @Test
    @DisplayName("다른 계정이 같은 것을 저장하면 그 계정의 북마크가 따로 생긴다")
    void anotherAccountGetsItsOwnBookmark() throws Exception {
        String otherToken = issueGuestToken();

        addItem(token, EGG_30).andExpect(status().isCreated());
        addItem(otherToken, EGG_30).andExpect(status().isCreated());

        assertThat(dslContext.fetchCount(BOOKMARK_ITEM)).isEqualTo(2);
    }

    @Test
    @DisplayName("없거나 판매 중지된 품목과 상품은 404다")
    void missingOrRetiredTargetIsNotFound() throws Exception {
        addItem(token, itemBookmark(MISSING_ID, 1, "EA"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ERR_NOT_FOUND"));
        addItem(token, itemBookmark(RETIRED_ITEM_ID, 1, "EA")).andExpect(status().isNotFound());
        addProduct(token, productBookmark(MISSING_ID)).andExpect(status().isNotFound());
        addProduct(token, productBookmark(RETIRED_PRODUCT_ID)).andExpect(status().isNotFound());
    }

    @ParameterizedTest(name = "{0}: {1}", quoteTextArguments = false)
    @CsvSource(delimiter = '|', textBlock = """
            size.unit   | {"itemId": 50, "size": {"amount": 30, "unit": "BOX"}}
            size.amount | {"itemId": 50, "size": {"amount": 0, "unit": "EA"}}
            size.amount | {"itemId": 50, "size": {"amount": 1.234, "unit": "KG"}}
            size        | {"itemId": 50}
            itemId      | {"size": {"amount": 30, "unit": "EA"}}
            quantity    | {"itemId": 50, "size": {"amount": 30, "unit": "EA"}, "quantity": 0}
            """)
    @DisplayName("잘못된 입력은 400이고, 어느 필드가 틀렸는지 알려 준다")
    void invalidInputIsValidationErrorOnThatField(String invalidField, String requestBody) throws Exception {
        addItem(token, requestBody)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ERR_VALIDATION"))
                .andExpect(jsonPath("$.errors[0].field").value(invalidField));

        assertThat(dslContext.fetchCount(BOOKMARK_ITEM)).isZero();
    }

    @Test
    @DisplayName("같은 요청이 동시에 와도 하나만 만들고, 모두 같은 북마크를 준다")
    void concurrentSameRequestsCreateOneRow() throws Exception {
        List<Integer> statuses = new ArrayList<>();
        List<Integer> ids = new ArrayList<>();
        for (MockHttpServletResponse response : sendAtTheSameTime(8, () -> addItem(token, EGG_30))) {
            statuses.add(response.getStatus());
            ids.add(JsonPath.read(response.getContentAsString(), "$.data.id"));
        }

        assertThat(statuses).containsOnlyOnce(201).containsOnly(201, 200);
        assertThat(ids).containsOnly(ids.getFirst());
        assertThat(dslContext.fetchCount(BOOKMARK_ITEM)).isEqualTo(1);
    }
}
