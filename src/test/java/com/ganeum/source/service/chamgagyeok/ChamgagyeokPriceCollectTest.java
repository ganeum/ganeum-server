package com.ganeum.source.service.chamgagyeok;

import static com.ganeum.global.jooq.Tables.CHAMGAGYEOK_PRICE;
import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.SourceApiStub.StubbedResponse;
import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.entity.FetchStatus;
import com.ganeum.source.entity.SourceFetch;
import com.ganeum.source.repository.bulk.ChamgagyeokBulkRepository;
import com.ganeum.source.repository.bulk.ChamgagyeokBulkRepository.ChamgagyeokProduct;
import com.ganeum.source.repository.command.SourceFetchRepository;
import com.ganeum.source.service.CollectionService;
import com.ganeum.source.service.FetchParams;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.stream.LongStream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@DisplayName("참가격 매장 가격 수집")
class ChamgagyeokPriceCollectTest extends IntegrationTestSupport {

    static final String PRICES = "/getProductPriceInfoSvc";
    static final LocalDate SURVEY_DATE = LocalDate.of(2026, 12, 4);

    @Autowired
    CollectionService collectionService;

    @Autowired
    SourceFetchRepository sourceFetchRepository;

    @Autowired
    ChamgagyeokBulkRepository chamgagyeokBulkRepository;

    @Test
    @DisplayName("상품마다 불러서 가격과 세일 정보를 저장한다")
    void savesPricesOfEveryProduct() {
        // given
        saveProducts(2);
        SOURCE_API.respond(PRICES, query -> {
            if (query.get("goodId").equals("1")) {
                return prices(price(
                        1,
                        951,
                        "<goodDcYn>Y</goodDcYn><goodDcStartDay>20261201</goodDcStartDay>"
                                + "<goodDcEndDay>20261214</goodDcEndDay>"));
            }
            return prices(price(2, 951, "<plusoneYn>Y</plusoneYn>") + price(2, 952, "<goodDcYn>N</goodDcYn>"));
        });

        // when
        SourceFetch sourceFetch = collect();

        // then
        assertThat(sourceFetch.getStatus()).isEqualTo(FetchStatus.SUCCEEDED);
        assertThat(sourceFetch.getRowCount()).isEqualTo(3);
        assertThat(SOURCE_API.receivedRequests())
                .allSatisfy(request -> assertThat(request.query()).containsEntry("goodInspectDay", "20261204"));
        assertThat(dslContext
                        .selectFrom(CHAMGAGYEOK_PRICE)
                        .orderBy(CHAMGAGYEOK_PRICE.GOOD_ID, CHAMGAGYEOK_PRICE.ENTP_ID)
                        .fetch())
                .satisfiesExactly(
                        discounted -> {
                            assertThat(discounted.getSurveyDate()).isEqualTo(SURVEY_DATE);
                            assertThat(discounted.getPrice()).isEqualTo(1280);
                            assertThat(discounted.getDiscounted()).isTrue();
                            assertThat(discounted.getDiscountEnd()).isEqualTo(LocalDate.of(2026, 12, 14));
                            assertThat(discounted.getInputAt()).isEqualTo(LocalDateTime.of(2026, 12, 11, 1, 5, 28));
                        },
                        plusOne -> {
                            assertThat(plusOne.getPlusOne()).isTrue();
                            assertThat(plusOne.getDiscounted()).isFalse();
                        },
                        regular -> assertThat(regular.getDiscounted()).isFalse());
    }

    @Test
    @DisplayName("다시 받으면 있던 가격은 그대로 두고 늦게 올라온 매장만 더한다")
    void collectingAgainAddsOnlyNewStores() {
        // given
        saveProducts(1);
        SOURCE_API.respond(PRICES, query -> prices(price(1, 951, "")));
        SourceFetch firstFetch = collect();
        SOURCE_API.respond(PRICES, query -> prices(price(1, 951, "") + price(1, 952, "")));

        // when
        SourceFetch secondFetch = collect();

        // then
        assertThat(secondFetch.getRowCount()).isOne();
        assertThat(secondFetch.getSkippedCount()).isOne();
        assertThat(dslContext
                        .select(CHAMGAGYEOK_PRICE.ENTP_ID, CHAMGAGYEOK_PRICE.SOURCE_FETCH_ID)
                        .from(CHAMGAGYEOK_PRICE)
                        .fetchMap(CHAMGAGYEOK_PRICE.ENTP_ID, CHAMGAGYEOK_PRICE.SOURCE_FETCH_ID))
                .containsEntry(951L, firstFetch.getId())
                .containsEntry(952L, secondFetch.getId());
    }

    @Test
    @DisplayName("도중에 실패하면 받은 만큼 남고, 다시 받으면 빠진 상품이 채워진다")
    void failureKeepsReceivedPrices() {
        // given
        saveProducts(3);
        SOURCE_API.respond(PRICES, query -> {
            if (query.get("goodId").equals("2")) {
                return new StubbedResponse(429, "<returnReasonCode>22</returnReasonCode>");
            }
            return prices(price(Integer.parseInt(query.get("goodId")), 951, ""));
        });

        // when: 두 번째 상품에서 하루 한도를 넘는다
        SourceFetch failedFetch = collect();

        // then
        assertThat(failedFetch.getStatus()).isEqualTo(FetchStatus.FAILED);
        assertThat(failedFetch.getError()).contains("하루 호출 한도");
        assertThat(failedFetch.getRowCount()).isOne();

        // when: 다시 받는다
        SOURCE_API.respond(PRICES, query -> prices(price(Integer.parseInt(query.get("goodId")), 951, "")));
        SourceFetch retriedFetch = collect();

        // then
        assertThat(retriedFetch.getRowCount()).isEqualTo(2);
        assertThat(retriedFetch.getSkippedCount()).isOne();
        assertThat(dslContext.fetchCount(CHAMGAGYEOK_PRICE)).isEqualTo(3);
    }

    @Test
    @DisplayName("조사하지 않은 날이면 앞의 상품만 확인하고 멈춘다")
    void stopsEarlyWhenNothingWasSurveyed() {
        // given
        saveProducts(50);
        SOURCE_API.respond(PRICES, query -> prices(""));

        // when
        SourceFetch sourceFetch = collect();

        // then
        assertThat(sourceFetch.getStatus()).isEqualTo(FetchStatus.SUCCEEDED);
        assertThat(sourceFetch.getRowCount()).isZero();
        assertThat(SOURCE_API.receivedRequests()).hasSize(ChamgagyeokPriceCollector.PROBE_PRODUCT_COUNT);
    }

    @Test
    @DisplayName("목록에서 빠진 상품이 많아도 지금 목록에 있는 상품부터 확인해서 조사한 날을 놓치지 않는다")
    void asksListedProductsFirst() {
        // given: 번호가 작은 상품 50개는 예전 목록에만 있고, 51번만 최근 목록에 있다
        saveProducts(50);
        chamgagyeokBulkRepository.overwriteProducts(
                2L, List.of(new ChamgagyeokProduct(51, "새 상품", "030204014", BigDecimal.TEN, "G", null)));
        SOURCE_API.respond(PRICES, query -> {
            if (query.get("goodId").equals("51")) {
                return prices(price(51, 951, ""));
            }
            return prices("");
        });

        // when
        SourceFetch sourceFetch = collect();

        // then
        assertThat(sourceFetch.getRowCount()).isOne();
    }

    @Test
    @DisplayName("상품 정보가 없으면 실패로 끝낸다")
    void failsWithoutProducts() {
        // when
        SourceFetch sourceFetch = collect();

        // then
        assertThat(sourceFetch.getError()).contains("상품 정보를 먼저");
    }

    private SourceFetch collect() {
        long fetchId =
                collectionService.collect(FetchSource.CHAMGAGYEOK_PRICE, FetchParams.ofDates(SURVEY_DATE, SURVEY_DATE));
        return sourceFetchRepository.findById(fetchId).orElseThrow();
    }

    private void saveProducts(int count) {
        chamgagyeokBulkRepository.overwriteProducts(
                1L,
                LongStream.rangeClosed(1, count)
                        .mapToObj(goodId ->
                                new ChamgagyeokProduct(goodId, "상품 " + goodId, "030204014", BigDecimal.TEN, "G", null))
                        .toList());
    }

    private static StubbedResponse prices(String records) {
        return new StubbedResponse(
                200, "<response><result>" + records + "</result><resultCode>00</resultCode></response>");
    }

    private static String price(int goodId, int entpId, String extraFields) {
        return """
                <iros.openapi.service.vo.goodPriceVO><goodInspectDay>20261204</goodInspectDay><entpId>%d</entpId>
                  <goodId>%d</goodId><goodPrice>1280</goodPrice><inputDttm>2026-12-11 10:05:28</inputDttm>%s
                </iros.openapi.service.vo.goodPriceVO>
                """.formatted(entpId, goodId, extraFields);
    }
}
