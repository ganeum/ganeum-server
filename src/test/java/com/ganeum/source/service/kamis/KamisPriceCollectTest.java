package com.ganeum.source.service.kamis;

import static com.ganeum.global.jooq.Tables.KAMIS_PRICE;
import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.SourceApiStub.StubbedResponse;
import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.entity.FetchStatus;
import com.ganeum.source.entity.SourceFetch;
import com.ganeum.source.repository.command.SourceFetchRepository;
import com.ganeum.source.service.CollectionService;
import com.ganeum.source.service.FetchParams;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@DisplayName("KAMIS 소매가격 수집")
class KamisPriceCollectTest extends IntegrationTestSupport {

    static final String PRICES = "/kamis/price";
    static final LocalDate FROM = LocalDate.of(2026, 12, 14);
    static final LocalDate TO = LocalDate.of(2026, 12, 27);

    static final String RICE = """
            {"ctgry_cd":"100","ctgry_nm":"식량작물","exmn_dd_cnvs_prc":"3215","exmn_dd_prc":"64300",
             "exmn_ymd":"20261224","grd_cd":"04","grd_nm":"상품","item_cd":"111","item_nm":"쌀","mrkt_cd":"0110212",
             "mrkt_nm":"경동","orgnl_reg_dt":"2026-12-24T14:55:20Z","se_cd":"01","sgg_cd":"1101","sgg_nm":"서울",
             "unit":"kg","unit_sz":"20","vrty_cd":"01","vrty_nm":"20kg"}""";
    static final String BEEF = """
            {"ctgry_cd":"500","ctgry_nm":"축산물","exmn_dd_cnvs_prc":null,"exmn_dd_prc":"18326","exmn_ymd":"20261227",
             "grd_cd":"1","grd_nm":"1++등급","item_cd":"4301","item_nm":"소","mrkt_cd":null,"mrkt_nm":null,
             "orgnl_reg_dt":null,"sgg_cd":"3911","sgg_nm":"제주","unit":"g","unit_sz":"100","vrty_cd":"21",
             "vrty_nm":"안심"}""";

    @Autowired
    CollectionService collectionService;

    @Autowired
    SourceFetchRepository sourceFetchRepository;

    @Test
    @DisplayName("모든 쪽을 받아 저장하고, 시장이 없는 축산물도 저장한다")
    void savesEveryPage() {
        // given
        SOURCE_API.respond(PRICES, query -> {
            if (query.get("pageNo").equals("1")) {
                return prices(2, RICE);
            }
            return prices(2, BEEF);
        });

        // when
        SourceFetch sourceFetch = collect();

        // then
        assertThat(sourceFetch.getStatus()).isEqualTo(FetchStatus.SUCCEEDED);
        assertThat(sourceFetch.getRowCount()).isEqualTo(2);
        assertThat(SOURCE_API.receivedRequests())
                .hasSize(2)
                .allSatisfy(request -> assertThat(request.query())
                        .containsEntry("cond[exmn_ymd::GTE]", "20261214")
                        .containsEntry("cond[exmn_ymd::LTE]", "20261227"));
        assertThat(dslContext
                        .selectFrom(KAMIS_PRICE)
                        .orderBy(KAMIS_PRICE.SURVEY_DATE)
                        .fetch())
                .satisfiesExactly(
                        rice -> {
                            assertThat(rice.getMarketCode()).isEqualTo("0110212");
                            assertThat(rice.getPrice()).isEqualTo(64300);
                            assertThat(rice.getConvertedPrice()).isEqualTo(3215);
                            assertThat(rice.getUnitSize()).isEqualByComparingTo("20");
                            assertThat(rice.getRegisteredAt()).isEqualTo(LocalDateTime.of(2026, 12, 24, 5, 55, 20));
                        },
                        beef -> {
                            assertThat(beef.getMarketCode()).isEmpty();
                            assertThat(beef.getConvertedPrice()).isNull();
                            assertThat(beef.getRegisteredAt()).isNull();
                        });
    }

    @Test
    @DisplayName("겹치는 기간을 다시 받아도 같은 가격은 한 번만 남는다. 시장이 없는 행도 같다")
    void overlappingPeriodIsSavedOnce() {
        // given
        SOURCE_API.respond(PRICES, query -> prices(2, RICE + "," + BEEF));
        collect();

        // when
        SourceFetch secondFetch = collect();

        // then
        assertThat(secondFetch.getRowCount()).isZero();
        assertThat(secondFetch.getSkippedCount()).isEqualTo(2);
        assertThat(dslContext.fetchCount(KAMIS_PRICE)).isEqualTo(2);
    }

    @Test
    @DisplayName("알려 준 건수보다 적게 오면 받은 만큼 저장하고 실패로 끝낸다")
    void missingPageFails() {
        // given
        SOURCE_API.respond(PRICES, query -> {
            if (query.get("pageNo").equals("1")) {
                return prices(3, RICE);
            }
            return prices(3, "");
        });

        // when
        SourceFetch sourceFetch = collect();

        // then
        assertThat(sourceFetch.getStatus()).isEqualTo(FetchStatus.FAILED);
        assertThat(sourceFetch.getError()).contains("3건 가운데 1건");
        assertThat(sourceFetch.getRowCount()).isOne();
    }

    @Test
    @DisplayName("쪽을 넘기는 사이에 순서가 바뀌어 같은 행이 두 번 오면, 빠진 행이 없을 때까지 다시 받는다")
    void readsAgainWhenPagesOverlap() {
        // given: 처음에는 두 쪽 모두 쌀이 오고, 다시 받으면 두 번째 쪽에 소고기가 온다
        AtomicInteger requestCount = new AtomicInteger();
        SOURCE_API.respond(PRICES, query -> {
            if (requestCount.incrementAndGet() == 4) {
                return prices(2, BEEF);
            }
            return prices(2, RICE);
        });

        // when
        SourceFetch sourceFetch = collect();

        // then
        assertThat(sourceFetch.getStatus()).isEqualTo(FetchStatus.SUCCEEDED);
        assertThat(sourceFetch.getRowCount()).isEqualTo(2);
        assertThat(sourceFetch.getSkippedCount()).isZero();
        assertThat(SOURCE_API.receivedRequests()).hasSize(4);
    }

    @Test
    @DisplayName("세 번 받아도 같은 행만 오면 받은 행은 남기고 실패로 끝낸다")
    void repeatedOverlapFails() {
        // given
        SOURCE_API.respond(PRICES, query -> prices(2, RICE));

        // when
        SourceFetch sourceFetch = collect();

        // then
        assertThat(sourceFetch.getStatus()).isEqualTo(FetchStatus.FAILED);
        assertThat(sourceFetch.getError()).contains("2건 가운데 1건만 저장됐어요");
        assertThat(sourceFetch.getRowCount()).isOne();
        assertThat(SOURCE_API.receivedRequests()).hasSize(6);
    }

    @Test
    @DisplayName("같은 행만 와도 전에 받은 행과 합쳐 빠진 행이 없으면 성공한다")
    void succeedsWhenEarlierFetchFillsTheRest() {
        // given: 앞의 수집은 쌀만 받고 실패했다
        SOURCE_API.respond(PRICES, query -> prices(2, RICE));
        collect();
        SOURCE_API.respond(PRICES, query -> prices(2, BEEF));

        // when
        SourceFetch sourceFetch = collect();

        // then
        assertThat(sourceFetch.getStatus()).isEqualTo(FetchStatus.SUCCEEDED);
        assertThat(sourceFetch.getRowCount()).isOne();
        assertThat(dslContext.fetchCount(KAMIS_PRICE)).isEqualTo(2);
    }

    @Test
    @DisplayName("다른 기간에 저장된 행은 세지 않는다")
    void ignoresRowsOutsidePeriod() {
        // given: 12월 1일의 쌀은 받으려는 기간 밖이다
        SOURCE_API.respond(PRICES, query -> prices(1, RICE.replace("20261224", "20261201")));
        collectionService.collect(
                FetchSource.KAMIS_RETAIL, FetchParams.ofDates(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 13)));
        SOURCE_API.respond(PRICES, query -> prices(2, BEEF));

        // when
        SourceFetch sourceFetch = collect();

        // then
        assertThat(sourceFetch.getStatus()).isEqualTo(FetchStatus.FAILED);
    }

    @Test
    @DisplayName("가격이 없는 기간은 0건으로 성공한다")
    void emptyPeriodSucceeds() {
        // given
        SOURCE_API.respond(PRICES, query -> prices(0, ""));

        // when
        SourceFetch sourceFetch = collect();

        // then
        assertThat(sourceFetch.getStatus()).isEqualTo(FetchStatus.SUCCEEDED);
        assertThat(sourceFetch.getRowCount()).isZero();
    }

    private SourceFetch collect() {
        long fetchId = collectionService.collect(FetchSource.KAMIS_RETAIL, FetchParams.ofDates(FROM, TO));
        return sourceFetchRepository.findById(fetchId).orElseThrow();
    }

    private static StubbedResponse prices(int totalCount, String records) {
        return new StubbedResponse(200, """
                {"response": {"header": {"resultCode": "0"},
                  "body": {"totalCount": %d, "items": {"item": [%s]}}}}
                """.formatted(totalCount, records));
    }
}
