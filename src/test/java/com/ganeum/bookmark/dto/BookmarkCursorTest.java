package com.ganeum.bookmark.dto;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

class BookmarkCursorTest {

    @Test
    void decodeReturnsTheEncodedPosition() {
        BookmarkCursor cursor =
                new BookmarkCursor(Instant.parse("2026-12-10T03:00:00.123Z"), BookmarkType.PRODUCT, 79L);

        assertThat(BookmarkCursor.decode(cursor.encode())).isEqualTo(cursor);
    }

    @ParameterizedTest
    @NullAndEmptySource
    void missingCursorStartsFromTheNewest(String cursor) {
        assertThat(BookmarkCursor.decode(cursor)).isNull();
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "{\"id\":3}",
                "{\"createdAt\":1,\"type\":\"FOLDER\",\"id\":3}",
                "{\"createdAt\":-1,\"type\":\"ITEM\",\"id\":3}",
                "{\"createdAt\":1,\"type\":\"ITEM\",\"id\":\"3\"}",
                "{\"createdAt\":1,\"type\":\"ITEM\",\"id\":3,\"x\":1}"
            })
    void brokenCursorIsValidationError(String cursorJson) {
        String cursor =
                Base64.getUrlEncoder().withoutPadding().encodeToString(cursorJson.getBytes(StandardCharsets.UTF_8));

        assertValidationError(cursor);
    }

    @Test
    void cursorThatIsNotBase64IsValidationError() {
        assertValidationError("not-base64!");
    }

    private static void assertValidationError(String cursor) {
        assertThatThrownBy(() -> BookmarkCursor.decode(cursor))
                .isInstanceOf(ApiException.class)
                .extracting(exception -> ((ApiException) exception).getErrorCode())
                .isEqualTo(ErrorCode.VALIDATION);
    }
}
