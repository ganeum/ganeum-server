package com.ganeum.global.pagination;

import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

public record SortValueCursor(String sort, BigDecimal value, long id) {

    private static final Pattern FORMAT = Pattern.compile(
            "\\{\"sort\":\"([A-Z_]{1,20})\",\"value\":(-?\\d{1,12}(?:\\.\\d{1,2})?),\"id\":(\\d{1,18})}");

    public static Optional<SortValueCursor> decode(String cursor, String sort) {
        if (cursor == null || cursor.isEmpty()) {
            return Optional.empty();
        }
        try {
            String cursorJson = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
            Matcher matcher = FORMAT.matcher(cursorJson);
            if (matcher.matches() && matcher.group(1).equals(sort)) {
                return Optional.of(
                        new SortValueCursor(sort, new BigDecimal(matcher.group(2)), Long.parseLong(matcher.group(3))));
            }
        } catch (IllegalArgumentException ignored) {
            // Base64가 아니면 아래에서 오류로 답한다.
        }
        throw new ApiException(ErrorCode.VALIDATION);
    }

    public String encode() {
        String cursorJson = "{\"sort\":\"" + sort + "\",\"value\":" + value.toPlainString() + ",\"id\":" + id + "}";
        return Base64.getUrlEncoder().withoutPadding().encodeToString(cursorJson.getBytes(StandardCharsets.UTF_8));
    }
}
