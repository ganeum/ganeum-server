package com.ganeum.bookmark.dto;

import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/** 마지막으로 보낸 북마크를 {@code {"createdAt":1764547200000,"type":"ITEM","id":5}}로 적어 Base64url로 감싼다. */
public record BookmarkCursor(Instant createdAt, BookmarkType type, long id) {

    private static final Pattern FORMAT =
            Pattern.compile("\\{\"createdAt\":(\\d{1,15}),\"type\":\"(ITEM|PRODUCT)\",\"id\":(\\d{1,18})}");

    public String encode() {
        String cursorJson =
                "{\"createdAt\":" + createdAt.toEpochMilli() + ",\"type\":\"" + type + "\",\"id\":" + id + "}";
        return Base64.getUrlEncoder().withoutPadding().encodeToString(cursorJson.getBytes(StandardCharsets.UTF_8));
    }

    public static @Nullable BookmarkCursor decode(@Nullable String cursor) {
        if (cursor == null || cursor.isEmpty()) {
            return null;
        }
        try {
            String cursorJson = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
            Matcher matcher = FORMAT.matcher(cursorJson);
            if (matcher.matches()) {
                return new BookmarkCursor(
                        Instant.ofEpochMilli(Long.parseLong(matcher.group(1))),
                        BookmarkType.valueOf(matcher.group(2)),
                        Long.parseLong(matcher.group(3)));
            }
        } catch (IllegalArgumentException ignored) {
            // Base64가 아니면 오류
        }
        throw new ApiException(ErrorCode.VALIDATION);
    }
}
