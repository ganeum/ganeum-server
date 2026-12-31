package com.ganeum.source.service.online;

import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.source.repository.query.SourceFetchQueryRepository.FetchAttempt;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("온라인 가격에서 오늘 받을 날짜")
class OnlinePriceDueTest {

    static final LocalDate TODAY = LocalDate.of(2026, 12, 29);
    static final LocalDate LATEST_PUBLISHED = LocalDate.of(2026, 12, 18);

    final OnlinePriceCollector collector = new OnlinePriceCollector(null, null, null);

    @Test
    @DisplayName("값이 온 마지막 날의 다음 날부터 11일 전까지 하루에 3일치씩 따라잡는다")
    void catchesUp() {
        assertThat(datesDueAfter(List.of(attempt(LATEST_PUBLISHED.minusDays(1), true, true))))
                .containsExactly(LATEST_PUBLISHED);
        assertThat(datesDueAfter(List.of(attempt(LATEST_PUBLISHED.minusDays(5), true, true))))
                .containsExactly(
                        LATEST_PUBLISHED.minusDays(4), LATEST_PUBLISHED.minusDays(3), LATEST_PUBLISHED.minusDays(2));
        assertThat(datesDueAfter(List.of(attempt(LATEST_PUBLISHED, true, true))))
                .isEmpty();
        assertThat(datesDueAfter(List.of())).first().isEqualTo(LATEST_PUBLISHED.minusDays(6));
    }

    @Test
    @DisplayName("실패했거나 값이 오지 않은 날은 다시 받는다")
    void retriesFailedAndEmptyDays() {
        // given
        List<FetchAttempt> attempts = List.of(
                attempt(LATEST_PUBLISHED.minusDays(2), true, true),
                attempt(LATEST_PUBLISHED.minusDays(1), true, false),
                attempt(LATEST_PUBLISHED, false, false));

        // when, then
        assertThat(datesDueAfter(attempts)).containsExactly(LATEST_PUBLISHED.minusDays(1), LATEST_PUBLISHED);
    }

    private List<LocalDate> datesDueAfter(List<FetchAttempt> attempts) {
        return collector.findDue(TODAY, attempts).stream()
                .map(params -> params.to())
                .toList();
    }

    private static FetchAttempt attempt(LocalDate priceDate, boolean succeeded, boolean received) {
        return new FetchAttempt(priceDate, priceDate, Instant.EPOCH, succeeded, received);
    }
}
