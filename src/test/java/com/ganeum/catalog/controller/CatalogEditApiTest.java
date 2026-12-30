package com.ganeum.catalog.controller;

import static com.ganeum.global.jooq.Tables.CATALOG_CHANGE;
import static com.ganeum.global.jooq.Tables.CATALOG_VERSION;
import static com.ganeum.global.jooq.Tables.ITEM;
import static com.ganeum.global.jooq.Tables.ITEM_ALIAS;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.account.service.AccessTokenService;
import com.ganeum.catalog.CatalogFixture;
import com.ganeum.catalog.service.CatalogSearchService;
import com.ganeum.global.jooq.tables.records.CatalogChangeRecord;
import com.ganeum.global.jooq.tables.records.CatalogVersionRecord;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDateTime;
import java.util.List;
import org.jooq.JSON;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

class CatalogEditApiTest extends IntegrationTestSupport {

    static final String CATEGORIES = "/api/v1/admin/categories";
    static final String ITEMS = "/api/v1/admin/items";
    static final String EGG = ITEMS + "/50";
    static final String FIRST_VERSION = "8e47df3";
    static final int ACTIVE_ITEM_COUNT = 232;
    static final int ACTIVE_PRODUCT_COUNT = 585;

    static final String NEW_ITEM = """
            {"categoryId": 1, "sourceName": "고사리", "name": "삶은 고사리", "judgeSource": "KAMIS",
             "compare": {"amount": 100, "unit": "G", "label": "100g"}}
            """;

    @Autowired
    AccessTokenService accessTokenService;

    @Autowired
    CatalogSearchService catalogSearchService;

    String adminToken;

    @BeforeEach
    void setUpCatalog() {
        CatalogFixture.load(dslContext);
        dslContext
                .insertInto(
                        CATALOG_VERSION,
                        CATALOG_VERSION.VERSION,
                        CATALOG_VERSION.ITEM_COUNT,
                        CATALOG_VERSION.PRODUCT_COUNT,
                        CATALOG_VERSION.CREATED_AT)
                .values(FIRST_VERSION, ACTIVE_ITEM_COUNT, ACTIVE_PRODUCT_COUNT, LocalDateTime.of(2026, 12, 8, 0, 0))
                .execute();
        adminToken = accessTokenService.issueAccessToken(ADMIN_ID);
    }

    @Test
    @DisplayName("품목 화면 이름을 고치면 바꾸기 전과 후의 값이 기록에 남고 X-Catalog-Version이 바뀐다")
    void renamingItemLeavesRecordAndNewVersion() throws Exception {
        // when
        ResultActions response = send(patch(EGG), """
                {"name": "달걀"}
                """);

        // then
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("달걀"))
                .andExpect(jsonPath("$.data.sourceName").value("계란"))
                .andExpect(jsonPath("$.data.compare.amount").value(30.0))
                .andExpect(jsonPath("$.data.compare.unit").value("EA"))
                .andExpect(jsonPath("$.data.iconKey").value("계란"))
                .andExpect(jsonPath("$.data.trendSource").value("KAMIS"));

        CatalogVersionRecord latestVersion = latestVersion();
        assertThat(latestVersion.getVersion()).isNotEqualTo(FIRST_VERSION);
        assertThat(latestVersion.getItemCount()).isEqualTo(ACTIVE_ITEM_COUNT);
        assertThat(latestVersion.getProductCount()).isEqualTo(ACTIVE_PRODUCT_COUNT);
        getAsAdmin("/api/v1/items?categoryId=3")
                .andExpect(header().string("X-Catalog-Version", latestVersion.getVersion()));

        CatalogChangeRecord change = onlyChange();
        assertThat(change.getAccountId()).isEqualTo(ADMIN_ID);
        assertThat(change.getVersion()).isEqualTo(latestVersion.getVersion());
        assertThat(change.getTargetType()).isEqualTo("ITEM");
        assertThat(change.getTargetId()).isEqualTo(50L);
        assertThat(change.getAction()).isEqualTo("UPDATE");
        assertThat(read(change.getBeforeValue(), "$.displayName")).isEqualTo("계란");
        assertThat(read(change.getAfterValue(), "$.displayName")).isEqualTo("달걀");
        assertThat(read(change.getBeforeValue(), "$.compareUnit")).isEqualTo("EA");
    }

    @Test
    @DisplayName("같은 값을 보내면 기록도 새 버전도 남기지 않는다")
    void sameValuesDoNotChangeVersion() throws Exception {
        // when
        ResultActions response = send(patch(EGG), """
                {"name": "계란", "compare": {"amount": 30, "unit": "EA", "label": "30구"}, "retired": false}
                """);

        // then
        response.andExpect(status().isOk());
        assertThat(latestVersion().getVersion()).isEqualTo(FIRST_VERSION);
        assertThat(dslContext.fetchCount(CATALOG_CHANGE)).isZero();
    }

    @Test
    @DisplayName("비교 단위, 아이콘, 추이 출처를 바꾸고 사용을 중지하면 앱의 품목 목록에서 빠진다")
    void retiredItemDisappearsFromList() throws Exception {
        // when
        ResultActions response = send(patch(EGG), """
                {"compare": {"amount": 10, "unit": "EA", "label": "10구"}, "iconKey": "달걀",
                 "trendSource": "NONE", "retired": true}
                """);

        // then
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.compare.amount").value(10.0))
                .andExpect(jsonPath("$.data.compare.label").value("10구"))
                .andExpect(jsonPath("$.data.iconKey").value("달걀"))
                .andExpect(jsonPath("$.data.trendSource").value("NONE"))
                .andExpect(jsonPath("$.data.retired").value(true));
        assertThat(latestVersion().getItemCount()).isEqualTo(ACTIVE_ITEM_COUNT - 1);
        getAsAdmin("/api/v1/items?categoryId=3&limit=300")
                .andExpect(jsonPath("$.data.items[?(@.id == 50)]").isEmpty());
    }

    @Test
    @DisplayName("새 품목은 사용 중지한 품목까지 통틀어 가장 큰 번호의 다음 번호를 받는다")
    void newItemGetsUnusedNumber() throws Exception {
        // given
        long lastItemId = 235L;
        dslContext
                .update(ITEM)
                .set(ITEM.RETIRED, true)
                .where(ITEM.ID.eq(lastItemId))
                .execute();

        // when
        ResultActions response = send(post(ITEMS), NEW_ITEM);

        // then
        response.andExpect(status().isCreated())
                .andExpect(header().string("Location", "http://localhost/api/v1/admin/items/" + (lastItemId + 1)))
                .andExpect(jsonPath("$.data.id").value(lastItemId + 1))
                .andExpect(jsonPath("$.data.trendSource").value("NONE"))
                .andExpect(jsonPath("$.data.retired").value(false));
        CatalogChangeRecord change = onlyChange();
        assertThat(change.getAction()).isEqualTo("CREATE");
        assertThat(change.getBeforeValue()).isNull();
        assertThat(read(change.getAfterValue(), "$.sourceName")).isEqualTo("고사리");
    }

    @Test
    @DisplayName("품목을 동시에 여러 개 추가해도 번호가 겹치지 않고 모두 기록된다")
    void simultaneousAddsGetDifferentNumbers() throws Exception {
        // when
        List<MockHttpServletResponse> responses = sendAtTheSameTime(List.of(
                () -> send(post(ITEMS), NEW_ITEM.replace("\"고사리\"", "\"도라지\"")),
                () -> send(post(ITEMS), NEW_ITEM.replace("\"고사리\"", "\"참외\"")),
                () -> send(post(ITEMS), NEW_ITEM.replace("\"고사리\"", "\"밤\"")),
                () -> send(post(ITEMS), NEW_ITEM.replace("\"고사리\"", "\"북어채\""))));

        // then
        assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsOnly(201);
        assertThat(dslContext.fetchValues(ITEM.ID)).contains(236L, 237L, 238L, 239L);
        assertThat(dslContext.fetchCount(CATALOG_CHANGE)).isEqualTo(4);
        assertThat(latestVersion().getItemCount()).isEqualTo(ACTIVE_ITEM_COUNT + 4);
    }

    @Test
    @DisplayName("원본 이름이 같은 품목은 409이고, 사용할 수 없는 카테고리면 400이다")
    void rejectsDuplicateItemAndUnusableCategory() throws Exception {
        // when
        ResultActions duplicateResponse = send(post(ITEMS), NEW_ITEM.replace("\"고사리\"", "\"배추\""));
        ResultActions missingCategoryResponse =
                send(post(ITEMS), NEW_ITEM.replace("\"categoryId\": 1", "\"categoryId\": 99"));

        // then
        duplicateResponse
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ERR_CONFLICT"));
        missingCategoryResponse
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ERR_VALIDATION"));
        assertThat(latestVersion().getVersion()).isEqualTo(FIRST_VERSION);
    }

    @Test
    @DisplayName("별칭을 추가하면 검색 인덱스를 다시 만들 때 반영되고, 지우면 찾을 수 없다")
    void aliasChangesSearchResult() throws Exception {
        // when: 별칭을 추가한다
        ResultActions addResponse = send(post(EGG + "/aliases"), """
                {"alias": " 에그 "}
                """);
        catalogSearchService.rebuildIfCatalogChanged();

        // then
        addResponse
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.aliases[1].alias").value("에그"));
        getAsAdmin("/api/v1/search?q=에그")
                .andExpect(jsonPath("$.data.items[0].item.id").value(50));

        // when: 추가한 별칭을 지운다
        int aliasId = JsonPath.read(addResponse.andReturn().getResponse().getContentAsString(), "$.data.aliases[1].id");
        ResultActions deleteResponse = send(delete(EGG + "/aliases/" + aliasId), "");
        catalogSearchService.rebuildIfCatalogChanged();

        // then
        deleteResponse.andExpect(status().isNoContent());
        getAsAdmin("/api/v1/search?q=에그")
                .andExpect(jsonPath("$.data.items[?(@.item.id == 50)]").isEmpty());
        CatalogChangeRecord lastChange = changes().getLast();
        assertThat(lastChange.getAction()).isEqualTo("DELETE");
        assertThat(lastChange.getAfterValue()).isNull();
        assertThat(read(lastChange.getBeforeValue(), "$.alias")).isEqualTo("에그");
    }

    @Test
    @DisplayName("이미 있는 별칭은 409이고, 다른 품목의 별칭은 지울 수 없다")
    void rejectsDuplicateAliasAndAliasOfAnotherItem() throws Exception {
        // given
        long eggAliasId = dslContext.fetchValue(ITEM_ALIAS.ID, ITEM_ALIAS.ITEM_ID.eq(50L));

        // when
        ResultActions duplicateResponse = send(post(EGG + "/aliases"), """
                {"alias": "달걀"}
                """);
        ResultActions deleteResponse = send(delete(ITEMS + "/1/aliases/" + eggAliasId), "");

        // then
        duplicateResponse.andExpect(status().isConflict());
        deleteResponse.andExpect(status().isNotFound());
        assertThat(dslContext.fetchExists(ITEM_ALIAS, ITEM_ALIAS.ID.eq(eggAliasId)))
                .isTrue();
    }

    @Test
    @DisplayName("원천 코드를 추가하고, 제외할 품종은 빈 문자열을 보내 지울 수 있다")
    void addsAndUpdatesSourceCode() throws Exception {
        // when: 추가한다
        ResultActions addResponse = send(post(EGG + "/source-codes"), """
                {"source": "KAMIS", "code": "500-9903", "note": "모든 품종", "excludedVarieties": "토종닭"}
                """);

        // then
        addResponse
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.sourceCodes[0].source").value("KAMIS"))
                .andExpect(jsonPath("$.data.sourceCodes[0].excludedVarieties").value("토종닭"));

        // when: 코드와 제외할 품종만 바꾼다
        int sourceCodeId =
                JsonPath.read(addResponse.andReturn().getResponse().getContentAsString(), "$.data.sourceCodes[0].id");
        ResultActions updateResponse = send(patch(EGG + "/source-codes/" + sourceCodeId), """
                {"code": "500-9903-21", "excludedVarieties": ""}
                """);

        // then
        updateResponse
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sourceCodes[0].code").value("500-9903-21"))
                .andExpect(jsonPath("$.data.sourceCodes[0].note").value("모든 품종"))
                .andExpect(jsonPath("$.data.sourceCodes[0].excludedVarieties").isEmpty());
        assertThat(changes()).extracting(CatalogChangeRecord::getAction).containsExactly("CREATE", "UPDATE");
    }

    @ParameterizedTest
    @ValueSource(strings = {"A", "9903", "500-9903-", "500-9903-2", "500_9903"})
    @DisplayName("KAMIS 코드의 형식이 틀리면 400이다")
    void rejectsMalformedKamisCode(String code) throws Exception {
        // when
        ResultActions response = send(post(EGG + "/source-codes"), """
                {"source": "KAMIS", "code": "%s"}
                """.formatted(code));

        // then
        response.andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("한 품목에 같은 원천 코드를 두 번 넣거나, 다른 코드와 같게 바꾸면 409다")
    void rejectsDuplicateSourceCode() throws Exception {
        // given
        send(post(EGG + "/source-codes"), "{\"source\": \"KAMIS\", \"code\": \"500-9903-21\"}")
                .andExpect(status().isCreated());
        ResultActions secondCode =
                send(post(EGG + "/source-codes"), "{\"source\": \"KAMIS\", \"code\": \"500-9903-23\"}");
        int secondCodeId =
                JsonPath.read(secondCode.andReturn().getResponse().getContentAsString(), "$.data.sourceCodes[1].id");

        // when
        ResultActions addResponse =
                send(post(EGG + "/source-codes"), "{\"source\": \"KAMIS\", \"code\": \"500-9903-21\"}");
        ResultActions updateResponse =
                send(patch(EGG + "/source-codes/" + secondCodeId), "{\"code\": \"500-9903-21\"}");

        // then
        addResponse.andExpect(status().isConflict());
        updateResponse.andExpect(status().isConflict());
    }

    @Test
    @DisplayName("카테고리를 추가하고, 이름과 순서를 바꾸고, 사용을 중지할 수 있다")
    void addsUpdatesAndRetiresCategory() throws Exception {
        // when: 추가한다
        ResultActions addResponse = send(post(CATEGORIES), """
                {"name": "반려동물", "order": 10, "judgeSource": "CHAMGAGYEOK"}
                """);

        // then
        addResponse
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.id").value(10))
                .andExpect(jsonPath("$.data.retired").value(false));

        // when: 이름과 순서를 바꾼다
        ResultActions updateResponse = send(patch(CATEGORIES + "/10"), """
                {"name": "반려용품", "order": 1}
                """);

        // then
        updateResponse
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("반려용품"))
                .andExpect(jsonPath("$.data.order").value(1));

        // when: 사용을 중지한다
        send(patch(CATEGORIES + "/10"), "{\"retired\": true}").andExpect(status().isOk());

        // then
        getAsAdmin("/api/v1/categories")
                .andExpect(jsonPath("$.data.items.length()").value(9));
        assertThat(changes()).extracting(CatalogChangeRecord::getAction).containsExactly("CREATE", "UPDATE", "UPDATE");
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            {"name": "  "}                                                    | name
            {"compare": {"amount": 0, "unit": "G", "label": "100g"}}           | compare.amount
            {"compare": {"amount": 1.234, "unit": "G", "label": "100g"}}       | compare.amount
            {"compare": {"amount": 100, "label": "100g"}}                      | compare.unit
            {"compare": {"amount": 100, "unit": "G"}}                          | compare.label
            """)
    @DisplayName("값이 맞지 않으면 400이고 카탈로그를 바꾸지 않는다")
    void invalidInputIsValidationError(String requestBody, String invalidField) throws Exception {
        // when
        ResultActions response = send(patch(EGG), requestBody);

        // then
        response.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ERR_VALIDATION"))
                .andExpect(jsonPath("$.errors[0].field").value(invalidField));
        assertThat(latestVersion().getVersion()).isEqualTo(FIRST_VERSION);
    }

    @Test
    @DisplayName("없는 품목과 카테고리는 404다")
    void missingTargetIsNotFound() throws Exception {
        // when
        ResultActions itemResponse = send(patch(ITEMS + "/9999"), "{\"name\": \"없는 품목\"}");
        ResultActions aliasResponse = send(post(ITEMS + "/9999/aliases"), "{\"alias\": \"없는 품목\"}");
        ResultActions categoryResponse = send(patch(CATEGORIES + "/99"), "{\"name\": \"없는 카테고리\"}");

        // then
        itemResponse.andExpect(status().isNotFound());
        aliasResponse.andExpect(status().isNotFound());
        categoryResponse.andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("관리자가 아닌 회원은 카탈로그를 바꿀 수 없다")
    void memberCannotEditCatalog() throws Exception {
        // given
        String memberToken = accessTokenService.issueAccessToken(7L);

        // when
        ResultActions response = mockMvc.perform(patch(EGG)
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + memberToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\": \"달걀\"}"));

        // then
        response.andExpect(status().isForbidden());
        assertThat(latestVersion().getVersion()).isEqualTo(FIRST_VERSION);
    }

    private ResultActions send(MockHttpServletRequestBuilder request, String requestBody) throws Exception {
        return mockMvc.perform(request.header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestBody));
    }

    private ResultActions getAsAdmin(String path) throws Exception {
        return mockMvc.perform(get(path).header(HttpHeaders.AUTHORIZATION, "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    private CatalogVersionRecord latestVersion() {
        return dslContext
                .selectFrom(CATALOG_VERSION)
                .orderBy(CATALOG_VERSION.ID.desc())
                .limit(1)
                .fetchSingle();
    }

    private List<CatalogChangeRecord> changes() {
        return dslContext.selectFrom(CATALOG_CHANGE).orderBy(CATALOG_CHANGE.ID).fetch();
    }

    private CatalogChangeRecord onlyChange() {
        return dslContext.fetchSingle(CATALOG_CHANGE);
    }

    private static Object read(JSON value, String path) {
        return JsonPath.read(value.data(), path);
    }
}
