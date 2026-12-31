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
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@DisplayName("온라인 판매글을 묶어 상품에 연결하기")
class OnlineGroupServiceTest extends IntegrationTestSupport {

    static final LocalDate PRICE_DATE = LocalDate.of(2026, 12, 18);
    static final String RAMEN_CODE = "A01110";
    static final long RAMEN = 115L;
    static final long CUP_RAMEN = 154L;
    static final long BIG_BOWL_PRODUCT = 255L;
    static final long SHIN_RAMEN_PRODUCT = 79L;

    @Autowired
    OnlineGroupService onlineGroupService;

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
    @DisplayName("같은 상품의 판매글이 5개 이상이면 승인할 묶음으로 올리고, 상품은 만들지 않는다")
    void clearGroupNeedsApproval() {
        // given
        saveListings(
                "오뚜기 도전 라면 120g",
                "오뚜기 도전 라면 120g 5개",
                "오뚜기 도전 라면 120g*20",
                "【오뚜기】 도전 라면 오뚜기 120g",
                "오뚜기 도전 라면 120g 40개",
                "오뚜기 도전 라면(120g) 10개");

        // when
        onlineGroupService.groupListings();

        // then
        assertThat(dslContext.fetchSingle(ONLINE_GROUP, ONLINE_GROUP.WAITING_REASON.eq("NEEDS_APPROVAL")))
                .satisfies(group -> {
                    assertThat(group.getItemId()).isEqualTo(RAMEN);
                    assertThat(group.getName()).isEqualTo("오뚜기 도전 라면");
                    assertThat(group.getAmount()).isEqualByComparingTo("120");
                    assertThat(group.getStatus()).isEqualTo("WAITING");
                    assertThat(group.getListingCount()).isEqualTo(5);
                    assertThat(linkedProductIds(group.getId())).isEmpty();
                });
        assertThat(dslContext.fetchCount(PRODUCT, PRODUCT.ORIGIN.eq("ONLINE"))).isZero();
        assertThat(dslContext.fetchCount(CATALOG_VERSION)).isZero();
        assertThat(parsedPacks()).containsExactlyInAnyOrder(1, 5, 20, 1, 40, 10);
    }

    @Test
    @DisplayName("이름과 한 개 용량이 같은 참가격 상품이 있으면 판매글이 하나여도 승인 없이 연결하고, 바뀐 것이 없으면 카탈로그 버전을 올리지 않는다")
    void linksToExistingProduct() {
        // given
        saveListings("농심 신라면 큰사발면 114g 16개");

        // when: 바뀐 것이 없는 날에도 한 번 더 돈다
        onlineGroupService.groupListings();
        onlineGroupService.groupListings();

        // then
        assertThat(dslContext
                        .select(PRODUCT_SOURCE_CODE.PRODUCT_ID)
                        .from(PRODUCT_SOURCE_CODE)
                        .where(PRODUCT_SOURCE_CODE.SOURCE.eq("ONLINE"))
                        .fetch(PRODUCT_SOURCE_CODE.PRODUCT_ID))
                .containsExactly(BIG_BOWL_PRODUCT);
        assertThat(dslContext.fetchCount(PRODUCT, PRODUCT.ORIGIN.eq("ONLINE"))).isZero();
        assertThat(dslContext.fetchCount(CATALOG_VERSION)).isOne();
    }

    @Test
    @DisplayName("브랜드가 【】에만 있고 뜻을 바꾸지 않는 말이 붙은 판매글도 연결하고, 모르는 회사나 다른 맛, 다른 용량의 판매글은 연결하지 않는다")
    void linksDespitePlainExtraWords() {
        // given
        saveListings(
                "【농심】 컵라면 신라면 큰사발면 야식 114g 16개",
                "【면나라】 컵라면 신라면 큰사발면 야식 114g 16개",
                "농심 신라면 큰사발면 김치맛 114g 16개",
                "농심 신라면 큰사발면 야식 120g 16개");

        // when
        onlineGroupService.groupListings();

        // then
        assertThat(dslContext.selectFrom(ONLINE_GROUP).orderBy(ONLINE_GROUP.ID).fetch())
                .satisfiesExactly(
                        linked -> {
                            assertThat(linkedProductIds(linked.getId())).containsExactly(BIG_BOWL_PRODUCT);
                            assertThat(linked.getListingCount()).isOne();
                        },
                        unknownMaker ->
                                assertThat(unknownMaker.getWaitingReason()).isEqualTo("FEW_LISTINGS"),
                        otherTaste -> assertThat(otherTaste.getWaitingReason()).isEqualTo("FEW_LISTINGS"),
                        otherSize -> assertThat(otherSize.getWaitingReason()).isEqualTo("FEW_LISTINGS"));
    }

    @Test
    @DisplayName("이름이 같은 상품에 한 개 용량이 없으면, 판매글의 무게가 한 개 무게인지 전체 무게인지 알 수 없어서 연결하지 않는다")
    void waitsWhenProductHasNoPieceSize() {
        // given: 신라면(5개입)에는 한 개 용량이 없다
        saveListings("신라면 120g 5개", "신라면 600g");

        // when
        onlineGroupService.groupListings();

        // then
        assertThat(dslContext.selectFrom(ONLINE_GROUP).fetch()).hasSize(2).allSatisfy(group -> {
            assertThat(group.getStatus()).isEqualTo("WAITING");
            assertThat(group.getWaitingReason()).isEqualTo("NO_PIECE_SIZE");
            assertThat(linkedProductIds(group.getId())).isEmpty();
        });
    }

    @Test
    @DisplayName("상품에 한 개 용량을 적어 두면 제조사가 붙은 판매글과 묶음 전체의 무게만 적은 판매글도 연결하고, 나중에 나온 판매글도 똑같이 읽는다")
    void linksByPieceSize() {
        // given: 신라면(5개입)의 한 개 용량은 120g이다
        savePieceSizeOfShinRamen();
        saveListings("농심 신라면 120g 20개", "신라면 600g");

        // when
        onlineGroupService.groupListings();

        // then
        assertThat(dslContext.selectFrom(ONLINE_GROUP).fetch())
                .hasSize(2)
                .allSatisfy(group -> assertThat(linkedProductIds(group.getId())).containsExactly(SHIN_RAMEN_PRODUCT));
        assertThat(parsedPacks()).containsExactlyInAnyOrder(20, 5);

        // when: 다음 날 같은 상품을 두 묶음 파는 글이 나왔다
        saveListing(RAMEN_CODE, 500, "신라면 600g 2개");
        onlineGroupService.groupListings();

        // then
        assertThat(dslContext.fetchCount(ONLINE_GROUP)).isEqualTo(2);
        assertThat(parsedPacks()).containsExactlyInAnyOrder(20, 5, 10);
    }

    @Test
    @DisplayName("전체 무게와 개수가 함께 적혀 있으면 새 상품으로 승인하지 않고 관리자가 묶음 수를 확인하게 한다")
    void waitsWhenWholePackIsAmbiguous() {
        // given: 600g이 다섯 개의 무게인지 한 개의 무게인지 알 수 없다
        savePieceSizeOfShinRamen();
        saveListings("신라면 600g 5개");

        // when
        onlineGroupService.groupListings();

        // then
        assertThat(dslContext.fetchSingle(ONLINE_GROUP)).satisfies(group -> {
            assertThat(group.getWaitingReason()).isEqualTo("NO_PIECE_SIZE");
            assertThat(linkedProductIds(group.getId())).isEmpty();
        });
    }

    @Test
    @DisplayName("혼합 세트와 규격을 읽을 수 없는 판매글, 가늠 품목이 아닌 판매글은 묶지 않는다")
    void excludesUnreadableListings() {
        // given
        saveListings("신라면컵 65g 4개 + 짜파게티범벅 70g 4개", "신라면 5개");
        saveListing("Z99999", 900, "여성 겨울 코트 500g");

        // when
        onlineGroupService.groupListings();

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
    @DisplayName("판매글이 모자라면 기다리다가 5개가 되면 승인할 묶음이 된다")
    void needsApprovalWhenListingsGrow() {
        // given
        saveListings("오뚜기 도전 라면 120g", "오뚜기 도전 라면 120g 5개", "오뚜기 도전 라면 120g 10개", "오뚜기 도전 라면 120g 20개");

        // when: 판매글이 4개다
        onlineGroupService.groupListings();

        // then
        assertThat(dslContext.fetchSingle(ONLINE_GROUP).getWaitingReason()).isEqualTo("FEW_LISTINGS");

        // when: 다음 날 하나가 더 나왔다
        saveListing(RAMEN_CODE, 500, "오뚜기 도전 라면 120g 40개");
        onlineGroupService.groupListings();

        // then
        assertThat(dslContext.fetchSingle(ONLINE_GROUP).getWaitingReason()).isEqualTo("NEEDS_APPROVAL");
    }

    @Test
    @DisplayName("다른 배치가 판매글을 더하고 있는 묶음은 판단하지 않고 다음에 확인한다")
    void skipsGroupBeingChanged() throws Exception {
        // given: 다시 확인할 묶음이 하나 있다
        saveListings("오뚜기 도전 라면 120g");
        onlineGroupService.groupListings();
        dslContext.update(ONLINE_GROUP).setNull(ONLINE_GROUP.WAITING_REASON).execute();

        // when: 다른 트랜잭션이 그 묶음을 쓰는 동안 확인한다
        dslContext.transaction(otherBatch -> {
            otherBatch.dsl().selectFrom(ONLINE_GROUP).forUpdate().fetch();
            CompletableFuture.runAsync(onlineGroupService::checkGroups).get(10, TimeUnit.SECONDS);
        });

        // then
        assertThat(dslContext.fetchSingle(ONLINE_GROUP).getWaitingReason()).isNull();

        // when: 다른 트랜잭션이 끝난 뒤에 다시 확인한다
        onlineGroupService.checkGroups();

        // then
        assertThat(dslContext.fetchSingle(ONLINE_GROUP).getWaitingReason()).isEqualTo("FEW_LISTINGS");
    }

    @Test
    @DisplayName("같은 번호의 이름이 다른 상품으로 바뀌면 앞의 가격은 그대로 앞의 상품에 남는다")
    void changedNameKeepsPastPrices() {
        // given
        saveListing(RAMEN_CODE, 1, "농심 신라면 큰사발면 114g 16개");
        onlineGroupService.groupListings();

        // when: 판매자가 같은 번호로 다른 상품을 판다
        saveListing(RAMEN_CODE, 1, "오뚜기 도전 라면 120g 5개");
        onlineGroupService.groupListings();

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

    private void savePieceSizeOfShinRamen() {
        dslContext
                .update(PRODUCT)
                .set(PRODUCT.PIECE_AMOUNT, BigDecimal.valueOf(120))
                .set(PRODUCT.PIECE_UNIT, "G")
                .where(PRODUCT.ID.eq(SHIN_RAMEN_PRODUCT))
                .execute();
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
