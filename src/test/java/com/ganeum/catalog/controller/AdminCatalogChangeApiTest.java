package com.ganeum.catalog.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.account.MemberFixture;
import com.ganeum.account.service.AccessTokenService;
import com.ganeum.catalog.CatalogFixture;
import com.jayway.jsonpath.JsonPath;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@DisplayName("카탈로그 변경 기록 API")
class AdminCatalogChangeApiTest extends IntegrationTestSupport {

    static final String CHANGES = "/api/v1/admin/catalog-changes";
    static final String EGG = "/api/v1/admin/items/50";
    static final String CABBAGE = "/api/v1/admin/items/1";
    static final String VEGETABLES = "/api/v1/admin/categories/1";
    static final long MEMBER_ID = 7L;

    @Autowired
    AccessTokenService accessTokenService;

    @BeforeEach
    void setUpCatalogAndAdmin() {
        CatalogFixture.load(dslContext);
        MemberFixture.save(dslContext, ADMIN_ID);
    }

    @Test
    @DisplayName("품목을 고치면 바꾸기 전과 후의 값, 바꾼 관리자, 버전이 맨 위에 나온다")
    void latestChangeComesFirst() throws Exception {
        // given
        edit(patch(CABBAGE), "{\"name\": \"알배추\"}");
        edit(patch(EGG), "{\"name\": \"달걀\"}");

        // when
        ResultActions response = getAs(ADMIN_ID, CHANGES);

        // then
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.items.length()").value(2))
                .andExpect(jsonPath("$.data.items[0].targetType").value("ITEM"))
                .andExpect(jsonPath("$.data.items[0].targetId").value(50))
                .andExpect(jsonPath("$.data.items[0].itemId").value(50))
                .andExpect(jsonPath("$.data.items[0].name").value("달걀"))
                .andExpect(jsonPath("$.data.items[0].action").value("UPDATE"))
                .andExpect(jsonPath("$.data.items[0].before.displayName").value("계란"))
                .andExpect(jsonPath("$.data.items[0].after.displayName").value("달걀"))
                .andExpect(jsonPath("$.data.items[0].admin.id").value(ADMIN_ID))
                .andExpect(jsonPath("$.data.items[0].admin.nickname").value("장보는곰"))
                .andExpect(jsonPath("$.data.items[0].version").isNotEmpty())
                .andExpect(jsonPath("$.data.items[0].createdAt").isNotEmpty())
                .andExpect(jsonPath("$.data.nextCursor").isEmpty());
    }

    @Test
    @DisplayName("별칭과 원천 코드의 기록에는 그 품목이, 카테고리의 기록에는 카테고리 이름이 나온다")
    void showsWhichItemOrCategoryChanged() throws Exception {
        // given
        int aliasId = read(edit(post(EGG + "/aliases"), "{\"alias\": \"에그\"}"), "$.data.aliases[1].id");
        edit(delete(EGG + "/aliases/" + aliasId), "");
        edit(post(EGG + "/source-codes"), "{\"source\": \"KAMIS\", \"code\": \"500-9903\"}");
        edit(patch(VEGETABLES), "{\"name\": \"채소류\"}");

        // when
        ResultActions response = getAs(ADMIN_ID, CHANGES);

        // then
        response.andExpect(jsonPath("$.data.items[0].targetType").value("CATEGORY"))
                .andExpect(jsonPath("$.data.items[0].itemId").isEmpty())
                .andExpect(jsonPath("$.data.items[0].name").value("채소류"))
                .andExpect(jsonPath("$.data.items[1].targetType").value("ITEM_SOURCE_CODE"))
                .andExpect(jsonPath("$.data.items[1].itemId").value(50))
                .andExpect(jsonPath("$.data.items[1].before").isEmpty())
                .andExpect(jsonPath("$.data.items[2].action").value("DELETE"))
                .andExpect(jsonPath("$.data.items[2].itemId").value(50))
                .andExpect(jsonPath("$.data.items[2].name").value("계란"))
                .andExpect(jsonPath("$.data.items[2].before.alias").value("에그"))
                .andExpect(jsonPath("$.data.items[2].after").isEmpty());
    }

    @Test
    @DisplayName("대상 종류와 품목 번호로 골라 볼 수 있다")
    void filtersByTargetTypeAndItem() throws Exception {
        // given
        edit(patch(EGG), "{\"name\": \"달걀\"}");
        edit(post(EGG + "/aliases"), "{\"alias\": \"에그\"}");
        edit(patch(CABBAGE), "{\"name\": \"알배추\"}");
        edit(patch(VEGETABLES), "{\"name\": \"채소류\"}");

        // when
        ResultActions itemChanges = getAs(ADMIN_ID, CHANGES + "?targetType=ITEM");
        ResultActions eggChanges = getAs(ADMIN_ID, CHANGES + "?itemId=50");
        ResultActions eggAliasChanges = getAs(ADMIN_ID, CHANGES + "?targetType=ITEM_ALIAS&itemId=50");

        // then
        assertThat(names(itemChanges)).containsExactly("알배추", "달걀");
        assertThat(AdminCatalogChangeApiTest.<List<String>>read(eggChanges, "$.data.items[*].targetType"))
                .containsExactly("ITEM_ALIAS", "ITEM");
        assertThat(names(eggAliasChanges)).containsExactly("달걀");
    }

    @Test
    @DisplayName("cursor로 넘기면 더 오래된 기록이 이어서 나온다")
    void cursorContinuesToOlderChanges() throws Exception {
        // given
        edit(patch(EGG), "{\"iconKey\": \"첫째\"}");
        edit(patch(EGG), "{\"iconKey\": \"둘째\"}");
        edit(patch(EGG), "{\"iconKey\": \"셋째\"}");

        // when: 첫 페이지를 읽는다
        ResultActions firstPage = getAs(ADMIN_ID, CHANGES + "?limit=2");

        // then
        assertThat(iconKeys(firstPage)).containsExactly("셋째", "둘째");

        // when: 받은 cursor로 다음 페이지를 읽는다
        String cursor = read(firstPage, "$.data.nextCursor");
        ResultActions secondPage = getAs(ADMIN_ID, CHANGES + "?limit=2&cursor=" + cursor);

        // then
        assertThat(iconKeys(secondPage)).containsExactly("첫째");
        secondPage.andExpect(jsonPath("$.data.nextCursor").isEmpty());
    }

    @ParameterizedTest
    @ValueSource(strings = {"?targetType=PRODUCT", "?itemId=egg", "?limit=101", "?cursor=broken"})
    @DisplayName("조건이 맞지 않으면 400이다")
    void invalidConditionIsValidationError(String query) throws Exception {
        // when
        ResultActions response = getAs(ADMIN_ID, CHANGES + query);

        // then
        response.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("ERR_VALIDATION"));
    }

    @Test
    @DisplayName("관리자가 아닌 회원은 403이다")
    void memberIsForbidden() throws Exception {
        // when
        ResultActions response = getAs(MEMBER_ID, CHANGES);

        // then
        response.andExpect(status().isForbidden());
    }

    private ResultActions edit(MockHttpServletRequestBuilder request, String requestBody) throws Exception {
        return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, bearer(ADMIN_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody))
                .andExpect(status().is2xxSuccessful());
    }

    private ResultActions getAs(long accountId, String path) throws Exception {
        return mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, bearer(accountId)));
    }

    private String bearer(long accountId) {
        return "Bearer " + accessTokenService.issueAccessToken(accountId);
    }

    private static List<String> names(ResultActions response) throws Exception {
        return read(response, "$.data.items[*].name");
    }

    private static List<String> iconKeys(ResultActions response) throws Exception {
        return read(response, "$.data.items[*].after.iconKey");
    }

    private static <T> T read(ResultActions response, String path) throws Exception {
        return JsonPath.read(response.andReturn().getResponse().getContentAsString(), path);
    }
}
