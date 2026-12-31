package com.ganeum.source.service.kamis;

import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.source.repository.query.SourceFetchQueryRepository.FetchAttempt;
import com.ganeum.source.service.FetchParams;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("KAMIS에서 오늘 받을 기간")
class KamisPriceDueTest {

    static final LocalDate TODAY = LocalDate.of(2026, 12, 29);

    final KamisPriceCollector collector = new KamisPriceCollector(null, null);

    @Test
    @DisplayName("처음에는 최근 2주를 먼저 받고, 나머지 1년치를 31일씩 오래된 것부터 빈 날 없이 나눠 받는다")
    void firstCollectionIsSplit() {
        // when
        List<FetchParams> dueParams = collector.findDue(TODAY, List.of());

        // then
        assertThat(dueParams).hasSize(13);
        assertThat(dueParams.getFirst()).isEqualTo(period("2026-12-15", "2026-12-28"));
        assertThat(dueParams.get(1).from()).isEqualTo(LocalDate.of(2025, 12, 28));
        assertThat(dueParams.getLast().to()).isEqualTo(LocalDate.of(2026, 12, 14));
        for (int index = 2; index < dueParams.size(); index++) {
            assertThat(dueParams.get(index).from())
                    .isEqualTo(dueParams.get(index - 1).to().plusDays(1));
        }
    }

    @Test
    @DisplayName("날마다 어제까지 2주를 다시 받고, 그보다 오래 멈췄으면 멈춘 다음 날부터 빠진 날도 받는다")
    void refreshesTwoWeeks() {
        assertThat(collector.findDue(TODAY, List.of(succeeded("2025-12-01", "2026-12-27"))))
                .containsExactly(period("2026-12-15", "2026-12-28"));
        assertThat(collector.findDue(TODAY, List.of(succeeded("2025-12-01", "2026-12-01"))))
                .containsExactly(period("2026-12-15", "2026-12-28"), period("2026-12-02", "2026-12-14"));
    }

    @Test
    @DisplayName("뒤의 기간을 받았어도 실패한 옛 기간은 성공할 때까지 다시 받는다")
    void refetchesFailedPeriodBehindLaterSuccess() {
        // given
        FetchAttempt earlier = succeeded("2025-12-01", "2026-08-02");
        FetchAttempt failed =
                new FetchAttempt(LocalDate.of(2026, 8, 3), LocalDate.of(2026, 10, 3), Instant.EPOCH, false, true);
        FetchAttempt later = succeeded("2026-10-04", "2026-12-27");

        // when
        List<FetchParams> dueParams = collector.findDue(TODAY, List.of(earlier, failed, later));
        List<FetchParams> dueAfterRefetch =
                collector.findDue(TODAY, List.of(earlier, failed, later, succeeded("2026-08-03", "2026-10-03")));

        // then
        assertThat(dueParams)
                .containsExactly(
                        period("2026-12-15", "2026-12-28"),
                        period("2026-08-03", "2026-09-02"),
                        period("2026-09-03", "2026-10-03"));
        assertThat(dueAfterRefetch).containsExactly(period("2026-12-15", "2026-12-28"));
    }

    private static FetchParams period(String from, String to) {
        return FetchParams.ofDates(LocalDate.parse(from), LocalDate.parse(to));
    }

    private static FetchAttempt succeeded(String firstDate, String lastDate) {
        return new FetchAttempt(LocalDate.parse(firstDate), LocalDate.parse(lastDate), Instant.EPOCH, true, true);
    }
}
