package com.ganeum.account;

import static com.ganeum.global.jooq.Tables.REFRESH_TOKEN;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ganeum.IntegrationTestSupport;
import java.time.LocalDateTime;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

class RefreshTokenSchemaTest extends IntegrationTestSupport {

    private static final long ACCOUNT_ID = 1L;
    private static final byte[] FAMILY_ID = new byte[16];
    private static final LocalDateTime CREATED_AT = LocalDateTime.of(2026, 12, 23, 0, 0);

    @Test
    @DisplayName("해시가 같은 refresh 토큰은 두 번 저장할 수 없다")
    void sameTokenHashCannotBeSavedTwice() {
        // given
        insertRefreshToken(tokenHash(1));

        // when, then
        assertThatThrownBy(() -> insertRefreshToken(tokenHash(1))).isInstanceOf(DataIntegrityViolationException.class);
    }

    @Test
    @DisplayName("한 번의 로그인에서 이어진 토큰은 같은 family_id로 여러 개 저장된다")
    void rotatedTokensShareOneFamily() {
        // when
        insertRefreshToken(tokenHash(1));
        insertRefreshToken(tokenHash(2));

        // then
        assertThat(dslContext.fetchCount(REFRESH_TOKEN, REFRESH_TOKEN.FAMILY_ID.eq(FAMILY_ID)))
                .isEqualTo(2);
    }

    private void insertRefreshToken(byte[] tokenHash) {
        dslContext
                .insertInto(REFRESH_TOKEN)
                .set(REFRESH_TOKEN.ACCOUNT_ID, ACCOUNT_ID)
                .set(REFRESH_TOKEN.TOKEN_HASH, tokenHash)
                .set(REFRESH_TOKEN.FAMILY_ID, FAMILY_ID)
                .set(REFRESH_TOKEN.EXPIRES_AT, CREATED_AT.plusDays(30))
                .set(REFRESH_TOKEN.CREATED_AT, CREATED_AT)
                .execute();
    }

    private static byte[] tokenHash(int lastByte) {
        byte[] tokenHash = new byte[32];
        tokenHash[31] = (byte) lastByte;
        return tokenHash;
    }
}
