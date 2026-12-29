package com.ganeum.source.service.online;

import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import com.ganeum.source.repository.query.OnlineGroupQueryRepository.ListingCountCursor;
import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

final class ListingCountCursorCodec {

    private static final Pattern FORMAT = Pattern.compile("\\{\"count\":(\\d{1,9}),\"id\":(\\d{1,18})}");

    private ListingCountCursorCodec() {}

    static String encode(ListingCountCursor cursor) {
        String cursorJson = "{\"count\":%d,\"id\":%d}".formatted(cursor.listingCount(), cursor.groupId());
        return Base64.getUrlEncoder().withoutPadding().encodeToString(cursorJson.getBytes(StandardCharsets.UTF_8));
    }

    static ListingCountCursor decode(String cursor) {
        if (cursor == null || cursor.isEmpty()) {
            return null;
        }
        try {
            String cursorJson = new String(Base64.getUrlDecoder().decode(cursor), StandardCharsets.UTF_8);
            Matcher matcher = FORMAT.matcher(cursorJson);
            if (matcher.matches()) {
                return new ListingCountCursor(Integer.parseInt(matcher.group(1)), Long.parseLong(matcher.group(2)));
            }
        } catch (IllegalArgumentException ignored) {
            // Base64가 아니면 오류
        }
        throw new ApiException(ErrorCode.VALIDATION);
    }
}
