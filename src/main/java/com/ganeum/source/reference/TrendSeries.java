package com.ganeum.source.reference;

import java.time.LocalDate;
import java.util.List;
import java.util.Set;

public record TrendSeries(
        TrendSource source, Set<Long> itemIds, LocalDate from, LocalDate to, List<TrendPoint> points) {

    private static final LocalDate LAST_DATE_OF_MYSQL = LocalDate.of(9999, 12, 31);

    public static TrendSeries ofWholePeriod(TrendSource source, Set<Long> itemIds, List<TrendPoint> points) {
        return new TrendSeries(source, itemIds, LocalDate.EPOCH, LAST_DATE_OF_MYSQL, points);
    }
}
