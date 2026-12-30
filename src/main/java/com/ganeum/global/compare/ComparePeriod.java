package com.ganeum.global.compare;

import java.time.LocalDate;
import java.time.Period;
import java.util.Arrays;
import java.util.Optional;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum ComparePeriod {
    ONE_MONTH("1M", "최근 1개월", Period.ofMonths(1)),
    THREE_MONTHS("3M", "최근 3개월", Period.ofMonths(3)),
    SIX_MONTHS("6M", "최근 6개월", Period.ofMonths(6)),
    ONE_YEAR("1Y", "최근 1년", Period.ofYears(1));

    private final String code;
    private final String displayName;
    private final Period length;

    public static Optional<ComparePeriod> ofCode(String code) {
        return Arrays.stream(values())
                .filter(period -> period.code.equals(code))
                .findFirst();
    }

    public LocalDate findFirstDate(LocalDate lastDate) {
        return lastDate.minus(length);
    }
}
