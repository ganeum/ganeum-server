package com.ganeum.catalog.controller;

import static com.ganeum.global.jooq.Tables.CATALOG_VERSION;
import static com.ganeum.global.jooq.Tables.CATEGORY;
import static com.ganeum.global.jooq.Tables.ITEM;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.account.MemberFixture;
import com.ganeum.account.service.AccessTokenService;
import com.ganeum.catalog.CatalogFixture;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

@DisplayName("관리자용 카탈로그 목록 API")
class AdminCatalogListApiTest extends IntegrationTestSupport {

    static final String ADMIN_ITEMS = "/api/v1/admin/items";
    static final String ADMIN_CATEGORIES = "/api/v1/admin/categories";
    static final long EGG_ID = 50L;
    static final long LIVESTOCK_ID = 3L;
    static final long MEMBER_ID = 7L;

    @Autowired
    AccessTokenService accessTokenService;

    @BeforeEach
    void setUpCatalog() {
        CatalogFixture.load(dslContext);
        dslContext
                .insertInto(CATALOG_VERSION)
                .set(CATALOG_VERSION.VERSION, "8e47df3")
                .set(CATALOG_VERSION.ITEM_COUNT, 232)
                .set(CATALOG_VERSION.PRODUCT_COUNT, 585)
                .set(CATALOG_VERSION.CREATED_AT, LocalDateTime.of(2026, 12, 8, 0, 0))
                .execute();
    }

    @Test
    @DisplayName("사용 중지한 품목은 관리자 목록에만 나오고, 별칭과 상품 수도 함께 온다")
    void retiredItemIsListedOnlyForAdmin() throws Exception {
        // given
        dslContext
                .update(ITEM)
                .set(ITEM.RETIRED, true)
                .where(ITEM.ID.eq(EGG_ID))
                .execute();

        // when
        ResultActions adminResponse = getAs(ADMIN_ID, ADMIN_ITEMS + "?limit=300");
        ResultActions appResponse = getAs(ADMIN_ID, "/api/v1/items?limit=300");

        // then
        String egg = "$.data.items[?(@.id == 50)]";
        adminResponse
                .andExpect(status().isOk())
                .andExpect(jsonPath(egg + ".name").value("계란"))
                .andExpect(jsonPath(egg + ".categoryId").value(3))
                .andExpect(jsonPath(egg + ".judgeSource").value("KAMIS"))
                .andExpect(jsonPath(egg + ".compareUnit").value("30구"))
                .andExpect(jsonPath(egg + ".retired").value(true))
                .andExpect(jsonPath(egg + ".aliases[0]").value("달걀"));
        appResponse.andExpect(jsonPath(egg).isEmpty());
        List<Integer> productCounts = read(adminResponse, "$.data.items[*].productCount");
        assertThat(productCounts).anyMatch(productCount -> productCount > 0);
    }

    @Test
    @DisplayName("cursor로 끝까지 넘기면 모든 품목이 번호 순서로 한 번씩 나온다")
    void readsEveryItemOnce() throws Exception {
        // when
        List<Integer> readIds = new ArrayList<>();
        String cursor = "";
        while (cursor != null) {
            ResultActions response = getAs(ADMIN_ID, ADMIN_ITEMS + "?limit=100&cursor=" + cursor);
            readIds.addAll(AdminCatalogListApiTest.<List<Integer>>read(response, "$.data.items[*].id"));
            cursor = read(response, "$.data.nextCursor");
        }

        // then
        assertThat(readIds).hasSize(dslContext.fetchCount(ITEM)).isSorted().doesNotHaveDuplicates();
    }

    @Test
    @DisplayName("사용 중지한 카테고리도 나오고, 품목 수는 사용 중인 것만 센다")
    void listsRetiredCategories() throws Exception {
        // given
        int activeItemCount = dslContext.fetchCount(ITEM, ITEM.CATEGORY_ID.eq(LIVESTOCK_ID), ITEM.RETIRED.isFalse());
        dslContext
                .update(ITEM)
                .set(ITEM.RETIRED, true)
                .where(ITEM.ID.eq(EGG_ID))
                .execute();
        dslContext
                .update(CATEGORY)
                .set(CATEGORY.RETIRED, true)
                .where(CATEGORY.ID.eq(LIVESTOCK_ID))
                .execute();

        // when
        ResultActions response = getAs(ADMIN_ID, ADMIN_CATEGORIES);

        // then
        String livestock = "$.data.items[?(@.id == 3)]";
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(dslContext.fetchCount(CATEGORY)))
                .andExpect(jsonPath(livestock + ".retired").value(true))
                .andExpect(jsonPath(livestock + ".judgeSource").value("KAMIS"))
                .andExpect(jsonPath(livestock + ".itemCount").value(activeItemCount - 1));
    }

    @Test
    @DisplayName("관리자가 자신을 확인하면 회원 정보가 온다")
    void adminChecksOwnAccount() throws Exception {
        // given
        MemberFixture.save(dslContext, ADMIN_ID);

        // when
        ResultActions response = getAs(ADMIN_ID, "/api/v1/admin/me");

        // then
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.id").value(ADMIN_ID))
                .andExpect(jsonPath("$.data.nickname").value("장보는곰"));
    }

    @ParameterizedTest
    @ValueSource(strings = {"/api/v1/admin/me", ADMIN_ITEMS, ADMIN_CATEGORIES})
    @DisplayName("관리자가 아닌 회원은 403이다")
    void memberIsForbidden(String path) throws Exception {
        // when
        ResultActions response = getAs(MEMBER_ID, path);

        // then
        response.andExpect(status().isForbidden());
    }

    @ParameterizedTest
    @ValueSource(strings = {"?limit=0", "?limit=301", "?cursor=broken"})
    @DisplayName("limit이 범위를 벗어나거나 cursor를 읽을 수 없으면 400이다")
    void invalidPageIsValidationError(String query) throws Exception {
        // when
        ResultActions response = getAs(ADMIN_ID, ADMIN_ITEMS + query);

        // then
        response.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("ERR_VALIDATION"));
    }

    private ResultActions getAs(long accountId, String path) throws Exception {
        return mockMvc.perform(get(path)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessTokenService.issueAccessToken(accountId)));
    }

    private static <T> T read(ResultActions response, String path) throws Exception {
        return JsonPath.read(response.andReturn().getResponse().getContentAsString(), path);
    }
}
