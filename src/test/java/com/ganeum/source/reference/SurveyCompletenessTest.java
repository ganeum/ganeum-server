package com.ganeum.source.reference;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.LocalDate;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("매장이 다 모인 참가격 조사일 고르기")
class SurveyCompletenessTest {

    static final LocalDate TODAY = LocalDate.of(2026, 12, 30);
    static final LocalDate LAST_SURVEY = LocalDate.of(2026, 11, 20);
    static final LocalDate NEW_SURVEY = LocalDate.of(2026, 12, 4);

    @Test
    @DisplayName("앞 조사 매장 수의 95%가 모이면 쓴다")
    void usesSurveyWhenMostStoresAreIn() {
        // when, then
        assertThat(SurveyCompleteness.findCompleteDates(Map.of(LAST_SURVEY, 440, NEW_SURVEY, 417), TODAY))
                .containsExactly(LAST_SURVEY);
        assertThat(SurveyCompleteness.findCompleteDates(Map.of(LAST_SURVEY, 440, NEW_SURVEY, 418), TODAY))
                .containsExactlyInAnyOrder(LAST_SURVEY, NEW_SURVEY);
    }

    @Test
    @DisplayName("35일이 지나면 매장이 모자라도 쓴다")
    void stopsWaitingAfterCollectingDays() {
        // given
        Map<LocalDate, Integer> storeCounts = Map.of(LAST_SURVEY, 440, NEW_SURVEY, 300);

        // when, then
        assertThat(SurveyCompleteness.findCompleteDates(storeCounts, NEW_SURVEY.plusDays(34)))
                .containsExactly(LAST_SURVEY);
        assertThat(SurveyCompleteness.findCompleteDates(storeCounts, NEW_SURVEY.plusDays(35)))
                .containsExactlyInAnyOrder(LAST_SURVEY, NEW_SURVEY);
    }

    @Test
    @DisplayName("비교할 앞 조사가 없으면 그대로 쓴다")
    void usesFirstSurvey() {
        // when, then
        assertThat(SurveyCompleteness.findCompleteDates(Map.of(NEW_SURVEY, 145), TODAY))
                .containsExactly(NEW_SURVEY);
    }
}
