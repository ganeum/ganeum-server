package com.ganeum.source.service.reference;

import static com.ganeum.global.jooq.Tables.ITEM_REFERENCE;
import static com.ganeum.global.jooq.Tables.ITEM_SOURCE_CODE;
import static com.ganeum.global.jooq.Tables.PRODUCT;
import static com.ganeum.source.SourcePriceFixture.link;
import static com.ganeum.source.SourcePriceFixture.saveKamisPrice;
import static com.ganeum.source.SourcePriceFixture.saveStorePrices;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.account.MemberFixture;
import com.ganeum.account.service.AccessTokenService;
import com.ganeum.catalog.CatalogFixture;
import com.ganeum.catalog.ProductSource;
import com.ganeum.global.jooq.tables.records.ItemReferenceRecord;
import com.ganeum.source.SourcePriceFixture.KamisVariety;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@DisplayName("품목 기준가와 범위 계산")
class ItemReferenceTest extends IntegrationTestSupport {

    static final LocalDate SURVEY_DATE = LocalDate.of(2026, 11, 17);
    static final long CUCUMBER = 10L;
    static final long GRAPE = 38L;
    static final long FRIED_RICE_ITEM = 127L;
    static final long STORE = 100L;
    static final KamisVariety THORNY_CUCUMBER = new KamisVariety("200-223-01", "가시계통", "상품", 10, "개");
    static final KamisVariety WHITE_CUCUMBER = new KamisVariety("200-223-02", "다다기계통", "상품", 10, "개");
    static final KamisVariety LOWER_WHITE_CUCUMBER = new KamisVariety("200-223-02", "다다기계통", "중품", 10, "개");

    @Autowired
    ReferenceService referenceService;

    @Autowired
    AccessTokenService accessTokenService;

    @BeforeEach
    void setUpCatalog() {
        CatalogFixture.load(dslContext);
        linkItem(CUCUMBER, "200-223", null);
    }

    @Test
    @DisplayName("품목 기준가는 중품을 뺀 조사 가격을 비교 단위로 바꿔 평균하고, 표본은 시장 수로 센다")
    void averagesSurveyPricesOfItem() {
        // given
        saveKamisPrice(dslContext, SURVEY_DATE, THORNY_CUCUMBER, "2601", "A", 18400);
        saveKamisPrice(dslContext, SURVEY_DATE, THORNY_CUCUMBER, "2601", "B", 11600);
        saveKamisPrice(dslContext, SURVEY_DATE, WHITE_CUCUMBER, "2601", "A", 9280);
        saveKamisPrice(dslContext, SURVEY_DATE, WHITE_CUCUMBER, "2601", "B", 11600);
        saveKamisPrice(dslContext, SURVEY_DATE, LOWER_WHITE_CUCUMBER, "2601", "B", 8000);

        // when
        referenceService.recalculate(ProductSource.KAMIS, SURVEY_DATE, SURVEY_DATE);

        // then
        assertThat(references(CUCUMBER)).hasSize(2).allSatisfy(reference -> {
            assertThat(reference.getKind()).isEqualTo("PRICE");
            assertThat(reference.getSource()).isEqualTo("KAMIS");
            assertThat(reference.getAsOf()).isEqualTo(SURVEY_DATE);
            assertThat(reference.getPrice()).isEqualTo(3816);
            assertThat(reference.getUnitPrice()).isEqualByComparingTo("3816");
            assertThat(reference.getSampleKind()).isEqualTo("MARKETS");
            assertThat(reference.getSampleCount()).isEqualTo(2);
        });
        assertThat(references(CUCUMBER))
                .extracting(ItemReferenceRecord::getRegionCode)
                .containsExactlyInAnyOrder("NATIONAL", "31");
    }

    @Test
    @DisplayName("연결에서 뺀 품종과 비교 단위로 바꿀 수 없는 가격은 쓰지 않는다")
    void skipsExcludedVarietiesAndUnconvertibleUnits() {
        // given: 포도의 비교 단위는 1kg이다
        linkItem(GRAPE, "400-414", "샤인머스켓");
        saveKamisPrice(
                dslContext, SURVEY_DATE, new KamisVariety("400-414-02", "거봉", "L과", 2, "kg"), "1101", "A", 20000);
        saveKamisPrice(
                dslContext, SURVEY_DATE, new KamisVariety("400-414-12", "샤인머스켓", "L과", 2, "kg"), "1101", "A", 40000);
        saveKamisPrice(dslContext, SURVEY_DATE, new KamisVariety("400-414-01", "캠벨얼리", "L과", 1, "개"), "1101", "A", 900);

        // when
        referenceService.recalculate(ProductSource.KAMIS, SURVEY_DATE, SURVEY_DATE);

        // then
        assertThat(references(GRAPE))
                .hasSize(2)
                .extracting(ItemReferenceRecord::getPrice)
                .containsOnly(10000);
    }

    @Test
    @DisplayName("품목 범위는 같은 날 상품들의 단위가격 가운데 최저와 최고이고, 사용을 중지한 상품은 뺀다")
    void rangeOfProducts() {
        // given
        List<Long> friedRiceProducts = dslContext
                .select(PRODUCT.ID)
                .from(PRODUCT)
                .where(PRODUCT.ITEM_ID.eq(FRIED_RICE_ITEM))
                .limit(3)
                .fetch(PRODUCT.ID);
        for (int index = 0; index < friedRiceProducts.size(); index++) {
            long productId = friedRiceProducts.get(index);
            link(dslContext, productId, ProductSource.CHAMGAGYEOK, String.valueOf(productId), "");
            dslContext
                    .update(PRODUCT)
                    .set(PRODUCT.AMOUNT, BigDecimal.valueOf(200))
                    .set(PRODUCT.RETIRED, index == 2)
                    .where(PRODUCT.ID.eq(productId))
                    .execute();
            saveStorePrices(dslContext, productId, SURVEY_DATE, STORE, 3000 + index * 1000);
        }

        // when
        referenceService.recalculate(ProductSource.CHAMGAGYEOK, SURVEY_DATE, SURVEY_DATE);

        // then
        assertThat(references(FRIED_RICE_ITEM)).singleElement().satisfies(range -> {
            assertThat(range.getKind()).isEqualTo("RANGE");
            assertThat(range.getSource()).isEqualTo("CHAMGAGYEOK");
            assertThat(range.getLowUnitPrice()).isEqualByComparingTo("1500");
            assertThat(range.getHighUnitPrice()).isEqualByComparingTo("2000");
            assertThat(range.getSampleKind()).isEqualTo("PRODUCTS");
            assertThat(range.getSampleCount()).isEqualTo(2);
        });
    }

    @Test
    @DisplayName("관리자가 비교 단위를 바꾸면 다음 수집을 기다리지 않고 지난 기준가까지 다시 계산한다")
    void recalculatesWhenAdminChangesCompareBasis() throws Exception {
        // given
        MemberFixture.save(dslContext, ADMIN_ID);
        saveKamisPrice(dslContext, SURVEY_DATE.minusDays(60), THORNY_CUCUMBER, "2601", "A", 10000);
        saveKamisPrice(dslContext, SURVEY_DATE, THORNY_CUCUMBER, "2601", "A", 12000);
        referenceService.recalculate(ProductSource.KAMIS, SURVEY_DATE, SURVEY_DATE);

        // when
        ResultActions response = sendAsAdmin(patch("/api/v1/admin/items/" + CUCUMBER), """
                {"compare": {"amount": 5, "unit": "EA", "label": "5개"}}
                """);

        // then
        response.andExpect(status().isOk());
        assertThat(references(CUCUMBER))
                .filteredOn(reference -> reference.getRegionCode().equals("31"))
                .extracting(ItemReferenceRecord::getPrice)
                .containsExactly(5000, 6000);
    }

    @Test
    @DisplayName("관리자가 원천 코드를 연결하면 그 품목의 기준가가 바로 생긴다")
    void calculatesWhenAdminLinksSourceCode() throws Exception {
        // given
        MemberFixture.save(dslContext, ADMIN_ID);
        saveKamisPrice(
                dslContext, SURVEY_DATE, new KamisVariety("400-414-02", "거봉", "L과", 2, "kg"), "1101", "A", 20000);

        // when
        ResultActions response = sendAsAdmin(post("/api/v1/admin/items/" + GRAPE + "/source-codes"), """
                {"source": "KAMIS", "code": "400-414"}
                """);

        // then
        response.andExpect(status().is2xxSuccessful());
        assertThat(references(GRAPE)).extracting(ItemReferenceRecord::getPrice).containsOnly(10000);
    }

    private ResultActions sendAsAdmin(MockHttpServletRequestBuilder request, String requestBody) throws Exception {
        return mockMvc.perform(
                request.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessTokenService.issueAccessToken(ADMIN_ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(requestBody));
    }

    private void linkItem(long itemId, String code, String excludedVarieties) {
        dslContext
                .insertInto(ITEM_SOURCE_CODE)
                .set(ITEM_SOURCE_CODE.ITEM_ID, itemId)
                .set(ITEM_SOURCE_CODE.SOURCE, "KAMIS")
                .set(ITEM_SOURCE_CODE.CODE, code)
                .set(ITEM_SOURCE_CODE.EXCLUDED_VARIETIES, excludedVarieties)
                .execute();
    }

    private List<ItemReferenceRecord> references(long itemId) {
        return dslContext
                .selectFrom(ITEM_REFERENCE)
                .where(ITEM_REFERENCE.ITEM_ID.eq(itemId))
                .orderBy(ITEM_REFERENCE.AS_OF)
                .fetch();
    }
}
