package com.ganeum.catalog.controller;

import static com.ganeum.catalog.ReferenceFixture.saveOnlineReference;
import static com.ganeum.catalog.ReferenceFixture.saveProductReference;
import static com.ganeum.catalog.ReferenceFixture.saveStoreReference;
import static com.ganeum.global.jooq.Tables.ITEM;
import static com.ganeum.global.jooq.Tables.PRODUCT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.catalog.CatalogFixture;
import com.ganeum.catalog.ProductSource;
import com.ganeum.catalog.ReferenceFixture;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

@DisplayName("상품 가격 API")
class ProductPriceApiTest extends IntegrationTestSupport {

    static final long RAMEN = 115L;
    static final long POLLOCK = 61L;
    static final long SHIN_RAMEN = 1L;
    static final long NEOGURI = 2L;
    static final long ONLINE_RAMEN = 5L;
    static final long RARE_RAMEN = 4L;
    static final long OLD_PRICE_RAMEN = 3L;
    static final long RETIRED_RAMEN = 6L;
    static final long TRIMMED_POLLOCK = 7L;

    LocalDate today;
    String token;

    @BeforeEach
    void setUpProducts() throws Exception {
        CatalogFixture.load(dslContext);
        ReferenceFixture.saveCatalogVersion(dslContext);
        today = LocalDate.now(ZoneId.of("Asia/Seoul"));
        dslContext.deleteFrom(PRODUCT).execute();
        saveProduct(SHIN_RAMEN, RAMEN, "신라면(5개입)", false);
        saveProduct(NEOGURI, RAMEN, "너구리(5개입)", false);
        saveProduct(ONLINE_RAMEN, RAMEN, "오뚜기 열라면", false);
        saveProduct(RARE_RAMEN, RAMEN, "맛있는라면(5개입)", false);
        saveProduct(OLD_PRICE_RAMEN, RAMEN, "옛날라면(5개입)", false);
        saveProduct(RETIRED_RAMEN, RAMEN, "단종라면(5개입)", true);
        saveProduct(TRIMMED_POLLOCK, POLLOCK, "냉동 손질 명태 (중)", false);
        saveStoreReference(dslContext, SHIN_RAMEN, today.minusDays(60), 3000, "600.00", 440);
        saveStoreReference(dslContext, SHIN_RAMEN, today.minusDays(40), 3080, "616.40", 412);
        saveOnlineReference(dslContext, SHIN_RAMEN, today.minusDays(11), 3900, "780.00", 25);
        saveStoreReference(dslContext, NEOGURI, today.minusDays(40), 3450, "690.00", 412);
        saveOnlineReference(dslContext, ONLINE_RAMEN, today.minusDays(11), 921, "921.00", 8);
        saveStoreReference(dslContext, RARE_RAMEN, today.minusDays(40), 3000, "600.00", 21);
        saveStoreReference(dslContext, OLD_PRICE_RAMEN, today.minusDays(91), 2500, "500.00", 300);
        saveStoreReference(dslContext, RETIRED_RAMEN, today.minusDays(40), 2000, "400.00", 300);
        saveProductReference(dslContext, TRIMMED_POLLOCK, ProductSource.KAMIS, today, 9000, null, "MARKETS", 34);
        token = issueGuestToken();
    }

    @Test
    @DisplayName("조사 매장이 많은 순서로 주고, 매장 가격이 있으면 온라인 가격보다 먼저 쓴다")
    void sortsByStores() throws Exception {
        // when
        ResultActions response = send("/items/" + RAMEN + "/products");

        // then: 온라인 가격만 있는 상품, 쓸 수 있는 가격이 없는 상품이 차례로 뒤에 온다
        response.andExpect(status().isOk())
                .andExpect(header().string("X-Catalog-Version", "8e47df3"))
                .andExpect(jsonPath("$.data.items[*].id")
                        .value(contains((int) SHIN_RAMEN, (int) NEOGURI, (int) RARE_RAMEN, (int) ONLINE_RAMEN, (int)
                                OLD_PRICE_RAMEN)))
                .andExpect(jsonPath("$.data.items[0].name").value("신라면(5개입)"))
                .andExpect(jsonPath("$.data.items[0].size").value("5개"))
                .andExpect(jsonPath("$.data.items[0].price").value(3080))
                .andExpect(jsonPath("$.data.items[0].unitPrice").value(616))
                .andExpect(jsonPath("$.data.items[0].stores").value(412))
                .andExpect(jsonPath("$.data.items[0].fewSamples").value(false))
                .andExpect(jsonPath("$.data.items[0].sources").value(contains("CHAMGAGYEOK", "ONLINE")))
                .andExpect(jsonPath("$.data.items[0].asOf")
                        .value(today.minusDays(40).toString()))
                .andExpect(jsonPath("$.data.items[2].fewSamples").value(true))
                .andExpect(jsonPath("$.data.items[3].price").value(921))
                .andExpect(jsonPath("$.data.items[3].stores").isEmpty())
                .andExpect(jsonPath("$.data.items[3].sources").value(contains("ONLINE")))
                .andExpect(jsonPath("$.data.items[4].price").isEmpty())
                .andExpect(jsonPath("$.data.items[4].sources").isEmpty())
                .andExpect(jsonPath("$.data.items[4].fewSamples").value(false))
                .andExpect(jsonPath("$.data.nextCursor").isEmpty());
    }

    @ParameterizedTest
    @ValueSource(ints = {1, 2, 3, 4, 5})
    @DisplayName("정렬 값이 같은 상품이 있어도 cursor로 이어 읽으면 모든 상품이 한 번씩 나온다")
    void walksEveryProductOnce(int limit) throws Exception {
        // when
        List<Integer> byStores = walk("STORES", limit);
        List<Integer> byUnitPrice = walk("UNIT_PRICE", limit);

        // then: 신라면과 너구리는 매장 수가 같다
        assertThat(byStores).containsExactly(1, 2, 4, 5, 3);
        assertThat(byUnitPrice).containsExactly(4, 1, 2, 5, 3);
    }

    @ParameterizedTest
    @ValueSource(strings = {"sort=NAME", "limit=0", "limit=101", "cursor=eyJpZCI6M30", "cursor=!!"})
    @DisplayName("정렬, 개수, cursor가 잘못되면 400이다")
    void invalidParameters(String query) throws Exception {
        // when, then
        send("/items/" + RAMEN + "/products?" + query).andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("정렬을 바꾸면서 앞의 정렬에서 받은 cursor를 보내면 400이다")
    void cursorOfOtherSort() throws Exception {
        // given
        String responseBody = send("/items/" + RAMEN + "/products?sort=STORES&limit=1")
                .andReturn()
                .getResponse()
                .getContentAsString();
        String storesCursor = JsonPath.read(responseBody, "$.data.nextCursor");

        // when, then
        send("/items/" + RAMEN + "/products?sort=UNIT_PRICE&cursor=" + storesCursor)
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("없거나 사용을 중지한 품목은 404다")
    void unknownItem() throws Exception {
        // given
        dslContext.update(ITEM).set(ITEM.RETIRED, true).where(ITEM.ID.eq(RAMEN)).execute();

        // when, then
        send("/items/99999/products").andExpect(status().isNotFound());
        send("/items/" + RAMEN + "/products").andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("상품 상세는 목록 한 항목에 품목 번호와 판매가 범위를 더한다")
    void productDetail() throws Exception {
        // when
        ResultActions response = send("/products/" + SHIN_RAMEN);

        // then
        response.andExpect(status().isOk())
                .andExpect(header().string("X-Catalog-Version", "8e47df3"))
                .andExpect(jsonPath("$.data.id").value(SHIN_RAMEN))
                .andExpect(jsonPath("$.data.itemId").value(RAMEN))
                .andExpect(jsonPath("$.data.name").value("신라면(5개입)"))
                .andExpect(jsonPath("$.data.price").value(3080))
                .andExpect(jsonPath("$.data.priceMin").value(2980))
                .andExpect(jsonPath("$.data.priceMax").value(3180))
                .andExpect(jsonPath("$.data.stores").value(412))
                .andExpect(jsonPath("$.data.sources").value(contains("CHAMGAGYEOK", "ONLINE")))
                .andExpect(jsonPath("$.data.product").doesNotExist());
    }

    @Test
    @DisplayName("비교 단위로 바꿀 수 없는 상품은 판매가만 주고, 쓸 수 있는 가격이 없는 상품은 가격이 모두 비어 있다")
    void productWithoutUnitPriceOrPrice() throws Exception {
        // when
        ResultActions trimmedPollock = send("/products/" + TRIMMED_POLLOCK);
        ResultActions oldPriceRamen = send("/products/" + OLD_PRICE_RAMEN);

        // then
        trimmedPollock
                .andExpect(jsonPath("$.data.price").value(9000))
                .andExpect(jsonPath("$.data.unitPrice").isEmpty())
                .andExpect(jsonPath("$.data.stores").value(34))
                .andExpect(jsonPath("$.data.sources").value(contains("KAMIS")));
        oldPriceRamen
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.price").isEmpty())
                .andExpect(jsonPath("$.data.priceMin").isEmpty())
                .andExpect(jsonPath("$.data.asOf").isEmpty());
    }

    @Test
    @DisplayName("없거나 사용을 중지한 상품, 중지한 품목의 상품은 404다")
    void unknownProduct() throws Exception {
        // given
        dslContext
                .update(ITEM)
                .set(ITEM.RETIRED, true)
                .where(ITEM.ID.eq(POLLOCK))
                .execute();

        // when, then
        send("/products/99999").andExpect(status().isNotFound());
        send("/products/" + RETIRED_RAMEN).andExpect(status().isNotFound());
        send("/products/" + TRIMMED_POLLOCK).andExpect(status().isNotFound());
    }

    private List<Integer> walk(String sort, int limit) throws Exception {
        List<Integer> productIds = new ArrayList<>();
        String cursor = "";
        while (cursor != null) {
            String responseBody = send("/items/%d/products?sort=%s&limit=%d&cursor=%s"
                            .formatted(RAMEN, sort, limit, cursor))
                    .andExpect(status().isOk())
                    .andReturn()
                    .getResponse()
                    .getContentAsString();
            List<Integer> pageProductIds = JsonPath.read(responseBody, "$.data.items[*].id");
            productIds.addAll(pageProductIds);
            cursor = JsonPath.read(responseBody, "$.data.nextCursor");
        }
        return productIds;
    }

    private void saveProduct(long id, long itemId, String name, boolean retired) {
        dslContext
                .insertInto(PRODUCT)
                .set(PRODUCT.ID, id)
                .set(PRODUCT.ITEM_ID, itemId)
                .set(PRODUCT.ORIGIN, "CATALOG")
                .set(PRODUCT.NAME, name)
                .set(PRODUCT.CLEAN_NAME, name)
                .set(PRODUCT.SPEC_LABEL, "5개")
                .set(PRODUCT.RETIRED, retired)
                .set(PRODUCT.CREATED_AT, LocalDateTime.of(2026, 12, 1, 0, 0))
                .execute();
    }

    private ResultActions send(String path) throws Exception {
        return mockMvc.perform(get("/api/v1" + path).header(HttpHeaders.AUTHORIZATION, "Bearer " + token));
    }
}
