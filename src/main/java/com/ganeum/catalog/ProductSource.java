package com.ganeum.catalog;

import java.time.LocalDate;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum ProductSource {
    KAMIS(30),
    CHAMGAGYEOK(90),
    ONLINE(30);

    private final int usableDays;

    public LocalDate findOldestUsableDate(LocalDate today) {
        return today.minusDays(usableDays);
    }
}
