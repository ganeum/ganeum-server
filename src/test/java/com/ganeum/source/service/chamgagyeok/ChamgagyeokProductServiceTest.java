package com.ganeum.source.service.chamgagyeok;

import static com.ganeum.global.jooq.Tables.CATALOG_VERSION;
import static com.ganeum.global.jooq.Tables.ITEM_SOURCE_CODE;
import static com.ganeum.global.jooq.Tables.ONLINE_GROUP;
import static com.ganeum.global.jooq.Tables.PRODUCT;
import static com.ganeum.global.jooq.Tables.PRODUCT_REFERENCE;
import static com.ganeum.global.jooq.Tables.PRODUCT_SOURCE_CODE;
import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.catalog.CatalogFixture;
import com.ganeum.catalog.ProductSource;
import com.ganeum.global.jooq.tables.records.ProductRecord;
import com.ganeum.source.SourcePriceFixture;
import com.ganeum.source.repository.bulk.ChamgagyeokBulkRepository;
import com.ganeum.source.repository.bulk.ChamgagyeokBulkRepository.ChamgagyeokProduct;
import com.ganeum.source.service.reference.ReferenceService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@DisplayName("참가격 상품을 카탈로그 상품으로 만들기")
class ChamgagyeokProductServiceTest extends IntegrationTestSupport {

    static final String RAMEN_CODE = "030201011";
    static final String FERMENTED_MILK_CODE = "030203008";
    static final String CABBAGE_CODE = "030102001";
    static final long RAMEN = 115L;
    static final long SPOON_YOGURT = 113L;
    static final long DRINK_YOGURT = 117L;
    static final long SHIN_RAMEN_PRODUCT = 79L;
    static final ChamgagyeokProduct SHIN_RAMEN = chamgagyeokProduct(553, "신라면(5개입)", RAMEN_CODE, 5, "EA");

    @Autowired
    ChamgagyeokProductService chamgagyeokProductService;

    @Autowired
    ReferenceService referenceService;

    @Autowired
    ChamgagyeokBulkRepository chamgagyeokBulkRepository;

    @BeforeEach
    void setUpCatalog() {
        CatalogFixture.load(dslContext);
        dslContext
                .deleteFrom(PRODUCT)
                .where(PRODUCT.ITEM_ID.ne(RAMEN), PRODUCT.SOURCE_KEY.startsWith("참가격"))
                .execute();
        saveSourceCode(RAMEN, RAMEN_CODE);
        saveSourceCode(SPOON_YOGURT, FERMENTED_MILK_CODE);
        saveSourceCode(DRINK_YOGURT, FERMENTED_MILK_CODE);
    }

    @Test
    @DisplayName("새 상품은 카탈로그의 다음 번호로 만들고 goodId를 연결한다")
    void createsNewProduct() {
        // given
        long lastProductId = lastCatalogProductId();
        receive(1L, with(chamgagyeokProduct(9001, "농심 짜파게티(140g*5입) 기획", RAMEN_CODE, 700, "G")));

        // when
        chamgagyeokProductService.syncProducts();

        // then
        ProductRecord product = product("참가격:9001");
        assertThat(product.getId()).isEqualTo(lastProductId + 1);
        assertThat(product.getItemId()).isEqualTo(RAMEN);
        assertThat(product.getOrigin()).isEqualTo("CATALOG");
        assertThat(product.getCleanName()).isEqualTo("농심짜파게티");
        assertThat(product.getSpecLabel()).isEqualTo("140g×5개");
        assertThat(product.getAmount()).isEqualByComparingTo("700");
        assertThat(product.getPackCount()).isEqualTo(5);
        assertThat(dslContext
                        .select(PRODUCT_SOURCE_CODE.CODE)
                        .from(PRODUCT_SOURCE_CODE)
                        .where(PRODUCT_SOURCE_CODE.PRODUCT_ID.eq(product.getId()))
                        .fetch(PRODUCT_SOURCE_CODE.CODE))
                .containsExactly("9001");
    }

    @Test
    @DisplayName("이름에 규격이 없으면 출처의 용량을 규격으로 보여 준다")
    void usesSourceAmountWithoutSpec() {
        // given
        receive(1L, with(chamgagyeokProduct(9002, "농심 육개장 사발면", RAMEN_CODE, 86, "G")));

        // when
        chamgagyeokProductService.syncProducts();

        // then
        assertThat(product("참가격:9002").getSpecLabel()).isEqualTo("86g");
    }

    @Test
    @DisplayName("이미 있는 상품은 번호를 유지하고, 같은 목록을 다시 받으면 카탈로그 버전을 올리지 않는다")
    void keepsExistingProduct() {
        // given
        receive(1L, with());
        chamgagyeokProductService.syncProducts();
        int versionCount = dslContext.fetchCount(CATALOG_VERSION);

        // when: 같은 목록을 다시 받는다
        receive(2L, with());
        chamgagyeokProductService.syncProducts();

        // then
        assertThat(product("참가격:553").getId()).isEqualTo(SHIN_RAMEN_PRODUCT);
        assertThat(dslContext.fetchCount(CATALOG_VERSION)).isEqualTo(versionCount);

        // when: 이름이 바뀌었다
        List<ChamgagyeokProduct> renamedProducts = with();
        renamedProducts.replaceAll(chamgagyeokProduct -> {
            if (chamgagyeokProduct.goodId() == SHIN_RAMEN.goodId()) {
                return chamgagyeokProduct(553, "농심 신라면(5개입)", RAMEN_CODE, 5, "EA");
            }
            return chamgagyeokProduct;
        });
        receive(3L, renamedProducts);
        chamgagyeokProductService.syncProducts();

        // then
        assertThat(product("참가격:553").getId()).isEqualTo(SHIN_RAMEN_PRODUCT);
        assertThat(product("참가격:553").getName()).isEqualTo("농심 신라면(5개입)");
        assertThat(dslContext.fetchCount(CATALOG_VERSION)).isEqualTo(versionCount + 1);
    }

    @Test
    @DisplayName("용량이 바뀌면 지난 조사일의 단위가격까지 다시 계산한다")
    void recalculatesReferencesOfChangedItems() {
        // given
        LocalDate oldSurveyDate = LocalDate.now().minusDays(80);
        SourcePriceFixture.saveStorePrices(dslContext, SHIN_RAMEN.goodId(), oldSurveyDate, 1L, 3000);
        receive(1L, with());
        chamgagyeokProductService.syncProducts();
        referenceService.recalculate(ProductSource.CHAMGAGYEOK, oldSurveyDate, oldSurveyDate);
        assertThat(shinRamenUnitPrice()).isEqualByComparingTo("600");

        // when
        List<ChamgagyeokProduct> shrunkProducts = with();
        shrunkProducts.replaceAll(chamgagyeokProduct -> {
            if (chamgagyeokProduct.goodId() == SHIN_RAMEN.goodId()) {
                return chamgagyeokProduct(553, "신라면(5개입)", RAMEN_CODE, 4, "EA");
            }
            return chamgagyeokProduct;
        });
        receive(2L, shrunkProducts);
        chamgagyeokProductService.syncProducts();

        // then
        assertThat(shinRamenUnitPrice()).isEqualByComparingTo("750");
    }

    @Test
    @DisplayName("목록에서 사라진 상품은 사용을 중지하고, 다시 나오면 같은 번호로 되살린다")
    void retiresAndRevivesProduct() {
        // given: 신라면만 빠진 목록
        List<ChamgagyeokProduct> listedProducts = with();
        listedProducts.removeIf(chamgagyeokProduct -> chamgagyeokProduct.goodId() == SHIN_RAMEN.goodId());
        receive(1L, listedProducts);

        // when
        chamgagyeokProductService.syncProducts();

        // then
        assertThat(product("참가격:553").getRetired()).isTrue();

        // when: 신라면이 다시 나왔다
        receive(2L, with());
        chamgagyeokProductService.syncProducts();

        // then
        assertThat(product("참가격:553").getRetired()).isFalse();
        assertThat(product("참가격:553").getId()).isEqualTo(SHIN_RAMEN_PRODUCT);
    }

    @Test
    @DisplayName("관리자가 품목의 참가격 코드를 바꾸면 옛 품목에 상품을 남기지 않는다")
    void retiresProductWithoutItem() {
        // given: 신라면만 다른 소분류로 옮겨 갔고, 그 소분류에는 이어진 품목이 없다
        List<ChamgagyeokProduct> listedProducts = with();
        listedProducts.removeIf(chamgagyeokProduct -> chamgagyeokProduct.goodId() == SHIN_RAMEN.goodId());
        listedProducts.add(chamgagyeokProduct(553, "신라면(5개입)", CABBAGE_CODE, 5, "EA"));
        receive(1L, listedProducts);

        // when
        chamgagyeokProductService.syncProducts();

        // then
        assertThat(product("참가격:553").getRetired()).isTrue();
    }

    @Test
    @DisplayName("한꺼번에 많이 사라지면 출처의 문제로 보고 하나도 중지하지 않는다")
    void keepsProductsWhenTooManyDisappear() {
        // given
        receive(1L, List.of(SHIN_RAMEN));

        // when
        chamgagyeokProductService.syncProducts();

        // then
        assertThat(dslContext.fetchCount(PRODUCT, PRODUCT.RETIRED.isTrue(), PRODUCT.SOURCE_KEY.startsWith("참가격")))
                .isZero();
    }

    @Test
    @DisplayName("발효유는 용량 단위로 떠먹는 요구르트와 마시는 요구르트를 나누고, 이어진 품목이 없는 신선식품은 만들지 않는다")
    void choosesItemByUnit() {
        // given
        receive(
                1L,
                with(
                        chamgagyeokProduct(9101, "빙그레 요플레(85g*4입)", FERMENTED_MILK_CODE, 340, "G"),
                        chamgagyeokProduct(9102, "불가리스(150ml)", FERMENTED_MILK_CODE, 150, "ML"),
                        chamgagyeokProduct(9103, "배추(1.5~2kg)", CABBAGE_CODE, 1, "MR")));

        // when
        chamgagyeokProductService.syncProducts();

        // then
        assertThat(product("참가격:9101").getItemId()).isEqualTo(SPOON_YOGURT);
        assertThat(product("참가격:9102").getItemId()).isEqualTo(DRINK_YOGURT);
        assertThat(dslContext.fetchExists(PRODUCT, PRODUCT.SOURCE_KEY.eq("참가격:9103")))
                .isFalse();
    }

    @Test
    @DisplayName("새 상품이 생긴 품목에서 기다리던 온라인 묶음은 바로 다시 확인해, 이름과 용량이 같으면 그 상품에 연결한다")
    void rechecksWaitingOnlineGroups() {
        // given
        dslContext
                .insertInto(ITEM_SOURCE_CODE)
                .set(ITEM_SOURCE_CODE.ITEM_ID, RAMEN)
                .set(ITEM_SOURCE_CODE.SOURCE, "ONLINE")
                .set(ITEM_SOURCE_CODE.CODE, "A01110")
                .execute();
        dslContext
                .insertInto(ONLINE_GROUP)
                .set(ONLINE_GROUP.ITEM_ID, RAMEN)
                .set(ONLINE_GROUP.CLEAN_NAME, "농심짜파게티")
                .set(ONLINE_GROUP.NAME, "농심 짜파게티")
                .set(ONLINE_GROUP.AMOUNT, BigDecimal.valueOf(140))
                .set(ONLINE_GROUP.UNIT, "G")
                .set(ONLINE_GROUP.STATUS, "WAITING")
                .set(ONLINE_GROUP.WAITING_REASON, "FEW_LISTINGS")
                .execute();
        receive(1L, with(chamgagyeokProduct(9001, "농심 짜파게티(140g*5입)", RAMEN_CODE, 700, "G")));

        // when
        chamgagyeokProductService.syncProducts();

        // then
        assertThat(dslContext.fetchSingle(ONLINE_GROUP)).satisfies(group -> {
            assertThat(group.getStatus()).isEqualTo("LINKED");
            assertThat(dslContext.fetchExists(
                            PRODUCT_SOURCE_CODE,
                            PRODUCT_SOURCE_CODE.PRODUCT_ID.eq(
                                    product("참가격:9001").getId()),
                            PRODUCT_SOURCE_CODE.SOURCE.eq("ONLINE"),
                            PRODUCT_SOURCE_CODE.CODE.eq(String.valueOf(group.getId()))))
                    .isTrue();
        });
    }

    private List<ChamgagyeokProduct> with(ChamgagyeokProduct... newProducts) {
        List<ChamgagyeokProduct> listedProducts = new ArrayList<>(dslContext
                .selectFrom(PRODUCT)
                .where(PRODUCT.SOURCE_KEY.startsWith("참가격"))
                .fetch(product -> new ChamgagyeokProduct(
                        Long.parseLong(product.getSourceKey().substring("참가격:".length())),
                        product.getName(),
                        RAMEN_CODE,
                        product.getAmount(),
                        product.getAmountUnit(),
                        null)));
        listedProducts.addAll(List.of(newProducts));
        return listedProducts;
    }

    private void receive(long fetchId, List<ChamgagyeokProduct> listedProducts) {
        chamgagyeokBulkRepository.overwriteProducts(fetchId, listedProducts);
    }

    private ProductRecord product(String sourceKey) {
        return dslContext.fetchSingle(PRODUCT, PRODUCT.SOURCE_KEY.eq(sourceKey));
    }

    private long lastCatalogProductId() {
        return dslContext
                .selectFrom(PRODUCT)
                .where(PRODUCT.ORIGIN.eq("CATALOG"))
                .orderBy(PRODUCT.ID.desc())
                .limit(1)
                .fetchSingle(PRODUCT.ID);
    }

    private void saveSourceCode(long itemId, String code) {
        dslContext
                .insertInto(ITEM_SOURCE_CODE)
                .set(ITEM_SOURCE_CODE.ITEM_ID, itemId)
                .set(ITEM_SOURCE_CODE.SOURCE, "CHAMGAGYEOK")
                .set(ITEM_SOURCE_CODE.CODE, code)
                .execute();
    }

    private static ChamgagyeokProduct chamgagyeokProduct(
            long goodId, String name, String subClassCode, int amount, String amountUnit) {
        return new ChamgagyeokProduct(goodId, name, subClassCode, BigDecimal.valueOf(amount), amountUnit, null);
    }

    private BigDecimal shinRamenUnitPrice() {
        return dslContext
                .fetchSingle(PRODUCT_REFERENCE, PRODUCT_REFERENCE.PRODUCT_ID.eq(SHIN_RAMEN_PRODUCT))
                .getUnitPrice();
    }
}
