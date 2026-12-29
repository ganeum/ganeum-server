package com.ganeum.source.service.online;

import static com.ganeum.global.jooq.Tables.CATALOG_VERSION;
import static com.ganeum.global.jooq.Tables.ITEM_SOURCE_CODE;
import static com.ganeum.global.jooq.Tables.ONLINE_GROUP;
import static com.ganeum.global.jooq.Tables.ONLINE_LISTING;
import static com.ganeum.global.jooq.Tables.PRODUCT;
import static com.ganeum.global.jooq.Tables.PRODUCT_SOURCE_CODE;
import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.catalog.CatalogFixture;
import com.ganeum.source.repository.bulk.OnlinePriceBulkRepository;
import com.ganeum.source.repository.bulk.OnlinePriceBulkRepository.ListingPrice;
import java.time.LocalDate;
import java.util.List;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@DisplayName("온라인 판매글을 묶어 상품으로 등록하기")
class OnlineProductServiceTest extends IntegrationTestSupport {

    static final LocalDate PRICE_DATE = LocalDate.of(2026, 12, 18);
    static final String RAMEN_CODE = "A01110";
    static final long RAMEN = 115L;
    static final long CUP_RAMEN = 154L;
    static final long FIRST_ONLINE_PRODUCT = 1_000_000L;
    static final long BIG_BOWL_PRODUCT = 255L;
    static final long SHIN_RAMEN_PRODUCT = 79L;

    @Autowired
    OnlineProductService onlineProductService;

    @Autowired
    OnlinePriceBulkRepository onlinePriceBulkRepository;

    @BeforeEach
    void setUpCatalog() {
        CatalogFixture.load(dslContext);
        for (long itemId : List.of(RAMEN, CUP_RAMEN)) {
            dslContext
                    .insertInto(ITEM_SOURCE_CODE)
                    .set(ITEM_SOURCE_CODE.ITEM_ID, itemId)
                    .set(ITEM_SOURCE_CODE.SOURCE, "ONLINE")
                    .set(ITEM_SOURCE_CODE.CODE, RAMEN_CODE)
                    .execute();
        }
    }

    @Test
    @DisplayName("같은 상품의 판매글이 5개 이상이면 온라인 상품으로 등록하고 묶음을 연결한다")
    void registersClearGroup() {
        // given
        saveListings(
                "오뚜기 열라면 120g",
                "오뚜기 열라면 120g 5개",
                "오뚜기 열라면 120g*20",
                "【오뚜기】 열라면 오뚜기 120g",
                "오뚜기 열라면 120g 40개",
                "오뚜기 열라면(120g) 10개");

        // when
        onlineProductService.registerProducts();

        // then
        assertThat(dslContext.fetchSingle(PRODUCT, PRODUCT.ORIGIN.eq("ONLINE"))).satisfies(product -> {
            assertThat(product.getId()).isEqualTo(FIRST_ONLINE_PRODUCT);
            assertThat(product.getItemId()).isEqualTo(RAMEN);
            assertThat(product.getSourceKey()).startsWith("온라인:");
            assertThat(product.getName()).isEqualTo("오뚜기 열라면");
            assertThat(product.getSpecLabel()).isEqualTo("120g");
            assertThat(product.getAmount()).isEqualByComparingTo("120");
        });
        assertThat(dslContext.fetchSingle(ONLINE_GROUP, ONLINE_GROUP.STATUS.eq("LINKED")))
                .satisfies(group -> {
                    assertThat(group.getListingCount()).isEqualTo(5);
                    assertThat(linkedProductIds(group.getId())).containsExactly(FIRST_ONLINE_PRODUCT);
                });
        assertThat(parsedPacks()).containsExactlyInAnyOrder(1, 5, 20, 1, 40, 10);
    }

    @Test
    @DisplayName("이름과 한 개 용량이 같은 참가격 상품이 있으면 판매글이 하나여도 그 상품에 연결한다")
    void linksToExistingProduct() {
        // given: 신라면(5개입)은 참가격에 한 개 용량이 없어서 이름만으로 잇는다
        saveListings("농심 신라면 큰사발면 114g 16개", "신라면 120g 5개");

        // when
        onlineProductService.registerProducts();

        // then
        assertThat(dslContext
                        .select(PRODUCT_SOURCE_CODE.PRODUCT_ID)
                        .from(PRODUCT_SOURCE_CODE)
                        .where(PRODUCT_SOURCE_CODE.SOURCE.eq("ONLINE"))
                        .fetch(PRODUCT_SOURCE_CODE.PRODUCT_ID))
                .containsExactlyInAnyOrder(BIG_BOWL_PRODUCT, SHIN_RAMEN_PRODUCT);
        assertThat(dslContext.fetchCount(PRODUCT, PRODUCT.ORIGIN.eq("ONLINE"))).isZero();
    }

    @Test
    @DisplayName("혼합 세트와 규격을 읽을 수 없는 판매글, 가늠 품목이 아닌 판매글은 묶지 않는다")
    void excludesUnreadableListings() {
        // given
        saveListings("신라면컵 65g 4개 + 짜파게티범벅 70g 4개", "신라면 5개");
        saveListing("Z99999", 900, "여성 겨울 코트 500g");

        // when
        onlineProductService.registerProducts();

        // then
        assertThat(dslContext.fetchCount(ONLINE_GROUP)).isZero();
        assertThat(dslContext
                        .select(ONLINE_LISTING.EXCLUDED_REASON)
                        .from(ONLINE_LISTING)
                        .orderBy(ONLINE_LISTING.PI)
                        .fetch(ONLINE_LISTING.EXCLUDED_REASON))
                .containsExactly("MIXED_SET", "UNPARSED", null);
    }

    @Test
    @DisplayName("판매글이 모자라면 기다리다가 5개가 되면 등록하고, 바뀐 것이 없으면 카탈로그 버전을 올리지 않는다")
    void registersWhenListingsGrow() {
        // given
        saveListings("오뚜기 열라면 120g", "오뚜기 열라면 120g 5개", "오뚜기 열라면 120g 10개", "오뚜기 열라면 120g 20개");

        // when: 판매글이 4개다
        onlineProductService.registerProducts();

        // then
        assertThat(dslContext.fetchSingle(ONLINE_GROUP).getWaitingReason()).isEqualTo("FEW_LISTINGS");
        assertThat(dslContext.fetchCount(CATALOG_VERSION)).isZero();

        // when: 다음 날 하나가 더 나왔다
        saveListing(RAMEN_CODE, 500, "오뚜기 열라면 120g 40개");
        onlineProductService.registerProducts();
        onlineProductService.registerProducts();

        // then
        assertThat(dslContext.fetchSingle(ONLINE_GROUP).getStatus()).isEqualTo("LINKED");
        assertThat(dslContext.fetchCount(CATALOG_VERSION)).isOne();
    }

    @Test
    @DisplayName("같은 번호의 이름이 다른 상품으로 바뀌면 앞의 가격은 그대로 앞의 상품에 남는다")
    void changedNameKeepsPastPrices() {
        // given
        saveListing(RAMEN_CODE, 1, "농심 신라면 큰사발면 114g 16개");
        onlineProductService.registerProducts();

        // when: 판매자가 같은 번호로 다른 상품을 판다
        saveListing(RAMEN_CODE, 1, "오뚜기 열라면 120g 5개");
        onlineProductService.registerProducts();

        // then
        assertThat(dslContext
                        .selectFrom(ONLINE_LISTING)
                        .orderBy(ONLINE_LISTING.ID)
                        .fetch())
                .satisfiesExactly(
                        earlier -> assertThat(linkedProductIds(earlier.getGroupId()))
                                .containsExactly(BIG_BOWL_PRODUCT),
                        later ->
                                assertThat(linkedProductIds(later.getGroupId())).isEmpty());
    }

    private void saveListings(String... names) {
        IntStream.range(0, names.length).forEach(index -> saveListing(RAMEN_CODE, index + 1, names[index]));
    }

    private void saveListing(String itemCode, long pi, String name) {
        onlinePriceBulkRepository.addPrices(
                1L, PRICE_DATE, List.of(new ListingPrice(pi, name, priceOf(name), priceOf(name), List.of(itemCode))));
    }

    private static int priceOf(String name) {
        Matcher packCount = Pattern.compile("(\\d+)개?$").matcher(name);
        if (packCount.find()) {
            return 900 * Integer.parseInt(packCount.group(1));
        }
        return 900;
    }

    private List<Long> linkedProductIds(long groupId) {
        return dslContext
                .select(PRODUCT_SOURCE_CODE.PRODUCT_ID)
                .from(PRODUCT_SOURCE_CODE)
                .where(PRODUCT_SOURCE_CODE.SOURCE.eq("ONLINE"), PRODUCT_SOURCE_CODE.CODE.eq(String.valueOf(groupId)))
                .fetch(PRODUCT_SOURCE_CODE.PRODUCT_ID);
    }

    private List<Integer> parsedPacks() {
        return dslContext
                .select(ONLINE_LISTING.PARSED_PACK)
                .from(ONLINE_LISTING)
                .fetch(ONLINE_LISTING.PARSED_PACK);
    }
}
