package com.ganeum.catalog;

import java.math.BigDecimal;
import java.time.LocalDate;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@RequiredArgsConstructor
public enum ProductSource {
    KAMIS(30, new BigDecimal("15.0")),
    CHAMGAGYEOK(90, new BigDecimal("5.0")),
    ONLINE(30, new BigDecimal("5.0"));

    private final int usableDays;

    @Getter
    private final BigDecimal defaultBandPercent;

    public LocalDate findOldestUsableDate(LocalDate today) {
        return today.minusDays(usableDays);
    }
}
