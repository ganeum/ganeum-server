package com.ganeum.source.service;

import static com.ganeum.global.jooq.Tables.KOSIS_INDEX;
import static com.ganeum.global.jooq.Tables.SOURCE_FETCH;
import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.SourceApiStub.StubbedResponse;
import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.entity.FetchStatus;
import com.ganeum.source.entity.SourceFetch;
import com.ganeum.source.repository.command.SourceFetchRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@DisplayName("오늘 받을 것 수집")
class CollectDueTest extends IntegrationTestSupport {

    static final String KAMIS_PRICES = "/kamis/price";
    static final String KOSIS_INDEXES = "/kosis/Param/statisticsParameterData.do";
    static final String NO_PRICES = "{\"response\": {\"body\": {\"totalCount\": 0, \"items\": {\"item\": []}}}}";

    @Autowired
    CollectionService collectionService;

    @Autowired
    SourceFetchService sourceFetchService;

    @Autowired
    SourceFetchRepository sourceFetchRepository;

    @Test
    @DisplayName("하나가 실패하면 멈추고, 다음에는 최근 2주를 받은 뒤 실패한 기간부터 이어서 받는다")
    void resumesFromFailedPeriod() {
        // given: 1년치를 나눠 받다가 세 번째 기간에서 출처가 멈춘다
        AtomicInteger callCount = new AtomicInteger();
        SOURCE_API.respond(KAMIS_PRICES, query -> {
            if (callCount.incrementAndGet() > 2) {
                return new StubbedResponse(500, "");
            }
            return new StubbedResponse(200, NO_PRICES);
        });

        // when: 처음 받는다
        collectionService.collectDue(FetchSource.KAMIS_RETAIL);

        // then
        assertThat(fetches())
                .extracting(SourceFetch::getStatus)
                .containsExactly(FetchStatus.SUCCEEDED, FetchStatus.SUCCEEDED, FetchStatus.FAILED);

        // when: 다음 날 다시 받는다
        SOURCE_API.respond(KAMIS_PRICES, NO_PRICES);
        collectionService.collectDue(FetchSource.KAMIS_RETAIL);

        // then
        List<SourceFetch> fetches = fetches();
        assertThat(fetches).hasSize(15);
        assertThat(fetches.get(3).getParams()).isEqualTo(fetches.get(0).getParams());
        assertThat(fetches.get(4).getParams()).isEqualTo(fetches.get(2).getParams());
        assertThat(fetches.getLast().getParams())
                .contains(LocalDate.now(ZoneId.of("Asia/Seoul")).minusDays(15).toString());
    }

    @Test
    @DisplayName("다른 곳에서 수집하고 있으면 건너뛴다")
    void skipsWhileRunning() {
        // given
        sourceFetchService.start(FetchSource.KAMIS_RETAIL, FetchParams.none());

        // when
        collectionService.collectDue(FetchSource.KAMIS_RETAIL);

        // then
        assertThat(fetches()).hasSize(1);
        assertThat(SOURCE_API.receivedRequests()).isEmpty();
    }

    @Test
    @DisplayName("한 시간 넘게 수집 중인 회차는 실패로 바꾸고 새로 받는다")
    void replacesAbandonedFetch() {
        // given
        long abandonedId = sourceFetchService.start(FetchSource.CHAMGAGYEOK_GOOD, FetchParams.none());
        dslContext
                .update(SOURCE_FETCH)
                .set(
                        SOURCE_FETCH.STARTED_AT,
                        Instant.now()
                                .minus(61, ChronoUnit.MINUTES)
                                .atOffset(ZoneOffset.UTC)
                                .toLocalDateTime())
                .execute();

        // when
        long fetchId = sourceFetchService.start(FetchSource.CHAMGAGYEOK_GOOD, FetchParams.none());

        // then
        assertThat(sourceFetchRepository.findById(abandonedId).orElseThrow()).satisfies(abandoned -> {
            assertThat(abandoned.getStatus()).isEqualTo(FetchStatus.FAILED);
            assertThat(abandoned.getError()).contains("서버가 꺼졌어요");
            assertThat(abandoned.getFinishedAt()).isNotNull();
        });
        assertThat(sourceFetchRepository.findById(fetchId).orElseThrow().getStatus())
                .isEqualTo(FetchStatus.RUNNING);
    }

    @Test
    @DisplayName("KOSIS는 지난달 지수가 들어올 때까지만 부른다")
    void kosisStopsAfterNewMonth() {
        // given
        String month =
                YearMonth.now(ZoneId.of("Asia/Seoul")).minusMonths(1).toString().replace("-", "");
        SOURCE_API.respond(KOSIS_INDEXES, """
                [{"TBL_ID":"DT_1M25112","C1":"T10","C2":"B01A01109","C2_NM":"라면","PRD_DE":"%s","DT":"103.5"}]
                """.formatted(month));

        // when
        collectionService.collectDue(FetchSource.KOSIS_INDEX);
        collectionService.collectDue(FetchSource.KOSIS_INDEX);

        // then
        assertThat(dslContext.fetchCount(KOSIS_INDEX)).isOne();
        assertThat(SOURCE_API.receivedRequests()).hasSize(1);
    }

    private List<SourceFetch> fetches() {
        return sourceFetchRepository.findAll();
    }
}
