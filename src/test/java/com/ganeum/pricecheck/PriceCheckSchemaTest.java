package com.ganeum.pricecheck;

import static com.ganeum.global.jooq.Tables.CHOICE_TOKEN;
import static com.ganeum.global.jooq.Tables.DAILY_USAGE;
import static com.ganeum.global.jooq.Tables.IDEMPOTENCY_KEY;
import static com.ganeum.global.jooq.Tables.PRICE_CHECK;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ganeum.IntegrationTestSupport;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import org.jooq.JSON;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

@DisplayName("판정 테이블의 제약")
class PriceCheckSchemaTest extends IntegrationTestSupport {

    static final long ACCOUNT_ID = 1L;
    static final long OTHER_ACCOUNT_ID = 2L;
    static final LocalDate TODAY = LocalDate.of(2026, 12, 31);
    static final LocalDateTime CREATED_AT = TODAY.atStartOfDay();

    @Test
    @DisplayName("되묻기와 판정 불가는 판정으로 저장할 수 없다")
    void savesOnlyJudgedResults() {
        // when
        insertPriceCheck("JUDGED", "NORMAL");
        insertPriceCheck("JUDGED_REFERENCE", "REFERENCE");

        // then
        assertThat(dslContext.fetchCount(PRICE_CHECK)).isEqualTo(2);
        assertThatThrownBy(() -> insertPriceCheck("NEEDS_CHOICE", "NORMAL")).hasMessageContaining("ck_price_check_2");
        assertThatThrownBy(() -> insertPriceCheck("NOT_FOUND", "NORMAL")).hasMessageContaining("ck_price_check_2");
    }

    @Test
    @DisplayName("한 계정은 같은 중복 요청 키를 한 번만 쓰고, 대소문자가 다르면 다른 키로 본다")
    void idempotencyKeyIsUniquePerAccount() {
        // when
        insertIdempotencyKey(ACCOUNT_ID, "8f1c-a");
        insertIdempotencyKey(ACCOUNT_ID, "8F1C-A");
        insertIdempotencyKey(OTHER_ACCOUNT_ID, "8f1c-a");

        // then
        assertThat(dslContext.fetchCount(IDEMPOTENCY_KEY)).isEqualTo(3);
        assertThatThrownBy(() -> insertIdempotencyKey(ACCOUNT_ID, "8f1c-a"))
                .isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("하루 사용량은 계정, 날짜, 종류마다 한 줄이라 날짜가 바뀌면 새로 센다")
    void oneUsagePerAccountDateAndKind() {
        // when
        insertUsage(TODAY, "PRICE_CHECK");
        insertUsage(TODAY, "GANEUMI_TURN");
        insertUsage(TODAY.plusDays(1), "PRICE_CHECK");

        // then
        assertThat(dslContext.fetchCount(DAILY_USAGE)).isEqualTo(3);
        assertThatThrownBy(() -> insertUsage(TODAY, "PRICE_CHECK")).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("같은 토큰은 두 번 저장할 수 없다")
    void choiceTokenIsUnique() {
        // given
        byte[] tokenHash = new byte[32];
        insertChoiceToken(tokenHash);

        // when, then
        assertThatThrownBy(() -> insertChoiceToken(tokenHash)).isInstanceOf(DataIntegrityViolationException.class);
    }

    private void insertPriceCheck(String status, String verdict) {
        dslContext
                .insertInto(PRICE_CHECK)
                .set(PRICE_CHECK.ACCOUNT_ID, ACCOUNT_ID)
                .set(PRICE_CHECK.ITEM_ID, 141L)
                .set(PRICE_CHECK.VIA, "DIRECT")
                .set(PRICE_CHECK.INPUT_PRICE, 2980)
                .set(PRICE_CHECK.PRICE_LABEL, "REGULAR")
                .set(PRICE_CHECK.STATUS, status)
                .set(PRICE_CHECK.PRIMARY_SOURCE, "CHAMGAGYEOK")
                .set(PRICE_CHECK.VERDICT, verdict)
                .set(PRICE_CHECK.UNIT_LABEL, "100ml당")
                .set(PRICE_CHECK.USER_UNIT_PRICE, new BigDecimal("331.11"))
                .set(PRICE_CHECK.RESULT, JSON.valueOf("{}"))
                .set(PRICE_CHECK.CREATED_AT, CREATED_AT)
                .execute();
    }

    private void insertIdempotencyKey(long accountId, String key) {
        dslContext
                .insertInto(IDEMPOTENCY_KEY)
                .set(IDEMPOTENCY_KEY.ACCOUNT_ID, accountId)
                .set(IDEMPOTENCY_KEY.IDEM_KEY, key)
                .set(IDEMPOTENCY_KEY.ENDPOINT, "CHECK-01")
                .set(IDEMPOTENCY_KEY.CREATED_AT, CREATED_AT)
                .execute();
    }

    private void insertUsage(LocalDate usageDate, String kind) {
        dslContext
                .insertInto(DAILY_USAGE)
                .set(DAILY_USAGE.ACCOUNT_ID, ACCOUNT_ID)
                .set(DAILY_USAGE.USAGE_DATE, usageDate)
                .set(DAILY_USAGE.KIND, kind)
                .execute();
    }

    private void insertChoiceToken(byte[] tokenHash) {
        dslContext
                .insertInto(CHOICE_TOKEN)
                .set(CHOICE_TOKEN.TOKEN_HASH, tokenHash)
                .set(CHOICE_TOKEN.KIND, "CHOICE")
                .set(CHOICE_TOKEN.ACCOUNT_ID, ACCOUNT_ID)
                .set(CHOICE_TOKEN.STATE, JSON.valueOf("{}"))
                .set(CHOICE_TOKEN.EXPIRES_AT, CREATED_AT.plusMinutes(10))
                .set(CHOICE_TOKEN.CREATED_AT, CREATED_AT)
                .execute();
    }
}
