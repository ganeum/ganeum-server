package com.ganeum.global.pagination;

import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** 마지막으로 보낸 행의 id를 {@code {"id":3}}로 적어 Base64url로 감싼다*/
public final class IdCursor {

    private static final Pattern FORMAT = Pattern.compile("\\{\"id\":(\\d{1,18})}");

    private IdCursor() {}

    public static String encode(long lastId) {
        String cursorJson = "{\"id\":" + lastId + "}";
        return Base64.getUrlEncoder().withoutPadding().encodeToString(cursorJson.getBytes(StandardCharsets.UTF_8));
    }

    public static long decode(String cursor) {
        if (cursor == null || cursor.isEmpty()) {
            return 0L;
        }
        try {
            String cursorJson = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
            Matcher matcher = FORMAT.matcher(cursorJson);
            if (matcher.matches()) {
                return Long.parseLong(matcher.group(1));
            }
        } catch (IllegalArgumentException ignored) {
            // Base64가 아니면 오류
        }
        throw new ApiException(ErrorCode.VALIDATION);
    }
}
