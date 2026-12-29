package com.ganeum.source.repository.bulk;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

final class UtcDateTimes {

    private UtcDateTimes() {}

    static LocalDateTime of(Instant instant) {
        if (instant == null) {
            return null;
        }
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
