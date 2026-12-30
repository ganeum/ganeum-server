package com.ganeum.source.service.kamis;

import static com.ganeum.global.jooq.Tables.CATALOG_VERSION;
import static com.ganeum.global.jooq.Tables.ITEM;
import static com.ganeum.global.jooq.Tables.ITEM_SOURCE_CODE;
import static com.ganeum.global.jooq.Tables.PRODUCT;
import static com.ganeum.global.jooq.Tables.PRODUCT_SOURCE_CODE;
import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.catalog.CatalogFixture;
import com.ganeum.global.jooq.tables.records.ProductRecord;
import com.ganeum.source.repository.bulk.KamisPriceBulkRepository;
import com.ganeum.source.repository.bulk.KamisPriceBulkRepository.KamisPrice;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@DisplayName("KAMIS 조사값을 카탈로그 상품으로 만들기")
class KamisProductServiceTest extends IntegrationTestSupport {

    static final long BEEF = 53L;
    static final long SQUID = 62L;
    static final long ANCHOVY = 71L;
    static final long CABBAGE = 1L;
    static final long SIRLOIN_PRODUCT = 539L;
    static final long FROZEN_SQUID_PRODUCT = 572L;

    @Autowired
    KamisProductService kamisProductService;

    @Autowired
    KamisPriceBulkRepository kamisPriceBulkRepository;

    @BeforeEach
    void setUpCatalog() {
        CatalogFixture.load(dslContext);
        setRule(BEEF, "VARIETY_GRADE", "500-4301");
        setRule(SQUID, "VARIETY_GRADE", "600-619");
        setRule(ANCHOVY, "GRADE", "600-638");
        saveSourceCode(CABBAGE, "200-211", null);
    }

    @Test
    @DisplayName("이미 있는 상품은 번호와 이름을 그대로 두고 KAMIS 코드와 등급만 연결한다")
    void keepsMigratedProduct() {
        // given
        dslContext
                .update(PRODUCT)
                .set(PRODUCT.NAME, "한우 꽃등심 1++등급")
                .where(PRODUCT.ID.eq(SIRLOIN_PRODUCT))
                .execute();
        savePrice("500", "4301", "22", "등심", "1++등급", 100, "g");

        // when
        kamisProductService.createProducts();
        kamisProductService.createProducts();

        // then
        assertThat(product("KAMIS:500-4301:등심 1++등급").getId()).isEqualTo(SIRLOIN_PRODUCT);
        assertThat(product("KAMIS:500-4301:등심 1++등급").getName()).isEqualTo("한우 꽃등심 1++등급");
        assertThat(linkedCodes(SIRLOIN_PRODUCT)).containsExactly("500-4301-22 1++등급");
        assertThat(dslContext.fetchCount(CATALOG_VERSION)).isOne();
    }

    @Test
    @DisplayName("새로 조사하는 품종은 상품으로 만든다")
    void createsNewVariety() {
        // given
        savePrice("600", "619", "03", "연근해(신선 냉장)", "大", 1, "마리");

        // when
        kamisProductService.createProducts();

        // then
        ProductRecord product = product("KAMIS:600-619:연근해(신선 냉장) 大");
        assertThat(product.getItemId()).isEqualTo(SQUID);
        assertThat(product.getOrigin()).isEqualTo("CATALOG");
        assertThat(product.getId()).isLessThan(1_000_000L);
        assertThat(product.getName()).isEqualTo("생물 오징어 (연근해·대)");
        assertThat(product.getSpecLabel()).isEqualTo("1마리");
        assertThat(linkedCodes(product.getId())).containsExactly("600-619-03 大");
    }

    @Test
    @DisplayName("KAMIS가 품종 이름을 바꿔도 코드와 등급이 같으면 상품을 다시 만들지 않는다")
    void keepsProductOfRenamedVariety() {
        // given
        dslContext
                .insertInto(PRODUCT_SOURCE_CODE)
                .set(PRODUCT_SOURCE_CODE.PRODUCT_ID, FROZEN_SQUID_PRODUCT)
                .set(PRODUCT_SOURCE_CODE.SOURCE, "KAMIS")
                .set(PRODUCT_SOURCE_CODE.CODE, "600-619-04")
                .set(PRODUCT_SOURCE_CODE.GRADE, "大")
                .execute();
        savePrice("600", "619", "04", "국산 연근해(냉동)", "大", 1, "마리");
        int productCount = dslContext.fetchCount(PRODUCT);

        // when
        kamisProductService.createProducts();

        // then
        assertThat(dslContext.fetchCount(PRODUCT)).isEqualTo(productCount);
        assertThat(linkedCodes(FROZEN_SQUID_PRODUCT)).containsExactly("600-619-04 大");
        assertThat(dslContext.fetchCount(CATALOG_VERSION)).isZero();
    }

    @Test
    @DisplayName("등급만으로 나누는 품목은 품종이 달라도 한 상품에 연결한다")
    void groupsByGrade() {
        // given
        savePrice("600", "638", "00", "마른멸치", "특대멸", 100, "g");
        savePrice("600", "638", "01", "국물용", "특대멸", 100, "g");

        // when
        kamisProductService.createProducts();

        // then
        assertThat(linkedCodes(product("KAMIS:600-638:특대멸").getId()))
                .containsExactly("600-638-00 특대멸", "600-638-01 특대멸");
    }

    @Test
    @DisplayName("나누는 기준이 없는 품목과 제외한 품종은 상품으로 만들지 않는다")
    void skipsOtherItems() {
        // given
        dslContext
                .update(ITEM_SOURCE_CODE)
                .set(ITEM_SOURCE_CODE.EXCLUDED_VARIETIES, "원양(냉동);연근해(신선 냉장)")
                .where(ITEM_SOURCE_CODE.ITEM_ID.eq(SQUID))
                .execute();
        savePrice("600", "619", "03", "연근해(신선 냉장)", "大", 1, "마리");
        savePrice("200", "211", "01", "봄", "상품", 1, "포기");
        int productCount = dslContext.fetchCount(PRODUCT);

        // when
        kamisProductService.createProducts();

        // then
        assertThat(dslContext.fetchCount(PRODUCT)).isEqualTo(productCount);
        assertThat(dslContext.fetchCount(PRODUCT_SOURCE_CODE)).isZero();
    }

    private void setRule(long itemId, String rule, String code) {
        dslContext
                .update(ITEM)
                .set(ITEM.KAMIS_PRODUCT_RULE, rule)
                .where(ITEM.ID.eq(itemId))
                .execute();
        saveSourceCode(itemId, code, null);
    }

    private void saveSourceCode(long itemId, String code, String excludedVarieties) {
        dslContext
                .insertInto(ITEM_SOURCE_CODE)
                .set(ITEM_SOURCE_CODE.ITEM_ID, itemId)
                .set(ITEM_SOURCE_CODE.SOURCE, "KAMIS")
                .set(ITEM_SOURCE_CODE.CODE, code)
                .set(ITEM_SOURCE_CODE.EXCLUDED_VARIETIES, excludedVarieties)
                .execute();
    }

    private void savePrice(
            String categoryCode,
            String itemCode,
            String varietyCode,
            String varietyName,
            String gradeName,
            int unitSize,
            String unit) {
        kamisPriceBulkRepository.addPrices(
                1L,
                List.of(new KamisPrice(
                        LocalDate.of(2026, 12, 28),
                        categoryCode,
                        itemCode,
                        "품목",
                        varietyCode,
                        varietyName,
                        "01",
                        gradeName,
                        "1101",
                        "서울",
                        "",
                        "",
                        BigDecimal.valueOf(unitSize),
                        unit,
                        10_000,
                        null,
                        null)));
    }

    private ProductRecord product(String sourceKey) {
        return dslContext.fetchSingle(PRODUCT, PRODUCT.SOURCE_KEY.eq(sourceKey));
    }

    private List<String> linkedCodes(long productId) {
        return dslContext
                .select(PRODUCT_SOURCE_CODE.CODE, PRODUCT_SOURCE_CODE.GRADE)
                .from(PRODUCT_SOURCE_CODE)
                .where(PRODUCT_SOURCE_CODE.PRODUCT_ID.eq(productId), PRODUCT_SOURCE_CODE.SOURCE.eq("KAMIS"))
                .orderBy(PRODUCT_SOURCE_CODE.CODE)
                .fetch(link -> link.value1() + " " + link.value2());
    }
}
