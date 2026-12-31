package com.ganeum.source.service.chamgagyeok;

import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.source.repository.query.SourceFetchQueryRepository.FetchAttempt;
import com.ganeum.source.service.FetchParams;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("참가격에서 오늘 받을 조사일")
class ChamgagyeokPriceDueTest {

    static final LocalDate TUESDAY = LocalDate.of(2026, 12, 29);
    static final LocalDate LAST_FRIDAY = LocalDate.of(2026, 12, 25);

    final ChamgagyeokPriceCollector collector = new ChamgagyeokPriceCollector(null, null, null);

    @Test
    @DisplayName("처음에는 가장 가까운 금요일을 받고, 받은 뒤에는 그 앞의 금요일로 넘어간다")
    void goesBackFromLastFriday() {
        assertThat(collector.findDue(TUESDAY, List.of())).containsExactly(survey(LAST_FRIDAY));
        assertThat(collector.findDue(TUESDAY.plusDays(1), List.of(attempt(LAST_FRIDAY, TUESDAY, true))))
                .containsExactly(survey(LAST_FRIDAY.minusWeeks(1)));
    }

    @Test
    @DisplayName("다섯 주를 모두 받았으면 쉬고, 받은 지 일주일이 되면 늦게 올라온 값을 다시 받는다")
    void refreshesAfterAWeek() {
        // given
        List<FetchAttempt> attempts = List.of(
                attempt(LAST_FRIDAY, TUESDAY, true),
                attempt(LAST_FRIDAY.minusWeeks(1), TUESDAY.plusDays(1), true),
                attempt(LAST_FRIDAY.minusWeeks(2), TUESDAY.plusDays(1), true),
                attempt(LAST_FRIDAY.minusWeeks(3), TUESDAY.plusDays(1), true),
                attempt(LAST_FRIDAY.minusWeeks(4), TUESDAY.plusDays(1), true));

        // when, then
        assertThat(collector.findDue(TUESDAY.plusDays(2), attempts)).isEmpty();
        assertThat(collector.findDue(TUESDAY.plusDays(7), attempts)).containsExactly(survey(LAST_FRIDAY.plusWeeks(1)));
        assertThat(collector.findDue(
                        TUESDAY.plusDays(7),
                        List.of(
                                attempts.get(0),
                                attempts.get(1),
                                attempts.get(2),
                                attempts.get(3),
                                attempt(LAST_FRIDAY.plusWeeks(1), TUESDAY.plusDays(6), true))))
                .containsExactly(survey(LAST_FRIDAY));
    }

    @Test
    @DisplayName("계속 실패하는 조사일이 있어도 다른 조사일을 막지 않는다")
    void failingSurveyDoesNotBlockOthers() {
        // given
        List<FetchAttempt> attempts = List.of(attempt(LAST_FRIDAY, TUESDAY, false));

        // when, then
        assertThat(collector.findDue(TUESDAY.plusDays(1), attempts)).containsExactly(survey(LAST_FRIDAY.minusWeeks(1)));
    }

    private static FetchParams survey(LocalDate date) {
        return FetchParams.ofDates(date, date);
    }

    private static FetchAttempt attempt(LocalDate surveyDate, LocalDate triedOn, boolean succeeded) {
        Instant startedAt = Instant.parse(triedOn.minusDays(1) + "T20:00:00Z");
        return new FetchAttempt(surveyDate, surveyDate, startedAt, succeeded, true);
    }
}
