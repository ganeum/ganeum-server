package com.ganeum.global.pagination;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class IdCursorTest {

    @ParameterizedTest
    @ValueSource(longs = {1L, 232L, 999_999_999_999_999_999L})
    void decodeReturnsTheEncodedId(long lastId) {
        assertThat(IdCursor.decode(IdCursor.encode(lastId))).isEqualTo(lastId);
    }

    @ParameterizedTest
    @NullAndEmptySource
    void missingCursorStartsFromTheBeginning(String cursor) {
        assertThat(IdCursor.decode(cursor)).isZero();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "not a cursor",
                "{\"id\":-1}",
                "{\"id\":\"3\"}",
                "{\"id\":3,\"x\":1}",
                "{\"id\":9223372036854775808}"
            })
    void brokenCursorIsValidationError(String cursorJson) {
        String cursor =
                Base64.getUrlEncoder().withoutPadding().encodeToString(cursorJson.getBytes(StandardCharsets.UTF_8));

        assertValidationError(cursor);
    }

    @ParameterizedTest
    @ValueSource(strings = {"not-base64!", "eyJpZCI6M30=="})
    void cursorThatIsNotBase64IsValidationError(String cursor) {
        assertValidationError(cursor);
    }

    private static void assertValidationError(String cursor) {
        assertThatThrownBy(() -> IdCursor.decode(cursor))
                .isInstanceOf(ApiException.class)
                .extracting(exception -> ((ApiException) exception).getErrorCode())
                .isEqualTo(ErrorCode.VALIDATION);
    }
}
