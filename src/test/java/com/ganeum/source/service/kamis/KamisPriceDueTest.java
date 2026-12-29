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
    @DisplayName("처음에는 1년치를 31일씩 오래된 것부터 빈 날 없이 나눠 받는다")
    void firstCollectionIsSplit() {
        // when
        List<FetchParams> dueParams = collector.findDue(TODAY, List.of());

        // then
        assertThat(dueParams).hasSize(12);
        assertThat(dueParams.getFirst().from()).isEqualTo(LocalDate.of(2025, 12, 28));
        assertThat(dueParams.getLast().to()).isEqualTo(LocalDate.of(2026, 12, 28));
        for (int index = 1; index < dueParams.size(); index++) {
            assertThat(dueParams.get(index).from())
                    .isEqualTo(dueParams.get(index - 1).to().plusDays(1));
        }
    }

    @Test
    @DisplayName("날마다 어제까지 2주를 다시 받고, 그보다 오래 멈췄으면 멈춘 다음 날부터 받는다")
    void refreshesTwoWeeks() {
        assertThat(collector.findDue(TODAY, List.of(succeeded(TODAY.minusDays(2)))))
                .containsExactly(FetchParams.ofDates(LocalDate.of(2026, 12, 15), LocalDate.of(2026, 12, 28)));
        assertThat(collector.findDue(TODAY, List.of(succeeded(LocalDate.of(2026, 12, 1)))))
                .containsExactly(FetchParams.ofDates(LocalDate.of(2026, 12, 2), LocalDate.of(2026, 12, 28)));
    }

    private static FetchAttempt succeeded(LocalDate lastDate) {
        return new FetchAttempt(lastDate, Instant.EPOCH, true, true);
    }
}
