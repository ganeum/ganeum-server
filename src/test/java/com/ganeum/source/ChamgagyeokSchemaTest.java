package com.ganeum.source;

import static com.ganeum.global.jooq.Tables.CHAMGAGYEOK_PRICE;
import static com.ganeum.global.jooq.Tables.SOURCE_FETCH;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ganeum.IntegrationTestSupport;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.jooq.JSON;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class ChamgagyeokSchemaTest extends IntegrationTestSupport {

    static final LocalDate SURVEY_DATE = LocalDate.of(2026, 12, 4);

    @Test
    @DisplayName("같은 출처는 한 번에 하나만 수집할 수 있다")
    void onlyOneRunningFetchPerSource() {
        // given
        insertFetch("KAMIS_RETAIL", "RUNNING");

        // when, then
        assertThatThrownBy(() -> insertFetch("KAMIS_RETAIL", "RUNNING"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("다른 출처는 함께 수집할 수 있고, 끝난 회차는 몇 개든 남는다")
    void otherSourcesAndFinishedFetchesAreAllowed() {
        // given
        insertFetch("KAMIS_RETAIL", "RUNNING");

        // when
        insertFetch("KOSIS_INDEX", "RUNNING");
        insertFetch("KAMIS_RETAIL", "SUCCEEDED");
        insertFetch("KAMIS_RETAIL", "SUCCEEDED");
        insertFetch("KAMIS_RETAIL", "FAILED");

        // then
        assertThat(dslContext.fetchCount(SOURCE_FETCH)).isEqualTo(5);
    }

    @Test
    @DisplayName("조사일, 상품, 매장이 같은 가격은 두 번 저장할 수 없다")
    void samePriceCannotBeSavedTwice() {
        // given
        insertPrice(1000L, 951L);
        insertPrice(1000L, 952L);

        // when, then
        assertThatThrownBy(() -> insertPrice(1000L, 951L)).isInstanceOf(DataIntegrityViolationException.class);
    }

    private void insertFetch(String source, String status) {
        dslContext
                .insertInto(SOURCE_FETCH)
                .set(SOURCE_FETCH.SOURCE, source)
                .set(SOURCE_FETCH.PARAMS, JSON.valueOf("{}"))
                .set(SOURCE_FETCH.STATUS, status)
                .set(SOURCE_FETCH.STARTED_AT, LocalDateTime.of(2026, 12, 29, 6, 0))
                .execute();
    }

    private void insertPrice(long goodId, long entpId) {
        dslContext
                .insertInto(CHAMGAGYEOK_PRICE)
                .set(CHAMGAGYEOK_PRICE.SOURCE_FETCH_ID, 1L)
                .set(CHAMGAGYEOK_PRICE.SURVEY_DATE, SURVEY_DATE)
                .set(CHAMGAGYEOK_PRICE.GOOD_ID, goodId)
                .set(CHAMGAGYEOK_PRICE.ENTP_ID, entpId)
                .set(CHAMGAGYEOK_PRICE.PRICE, 1280)
                .set(CHAMGAGYEOK_PRICE.DISCOUNTED, false)
                .set(CHAMGAGYEOK_PRICE.PLUS_ONE, false)
                .execute();
    }
}
