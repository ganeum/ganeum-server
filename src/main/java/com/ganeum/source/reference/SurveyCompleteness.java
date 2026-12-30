package com.ganeum.source.reference;

import java.time.LocalDate;
import java.util.Map;
import java.util.NavigableMap;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

public final class SurveyCompleteness {

    public static final int COLLECTING_DAYS = 35;

    public static final int RECHECK_DAYS = COLLECTING_DAYS + 7;

    public static final int COMPARED_DAYS = 84;

    private static final double COMPLETE_RATIO = 0.95;

    private SurveyCompleteness() {}

    public static Set<LocalDate> findCompleteDates(Map<LocalDate, Integer> storeCounts, LocalDate today) {
        NavigableMap<LocalDate, Integer> sortedCounts = new TreeMap<>(storeCounts);
        return sortedCounts.keySet().stream()
                .filter(surveyDate -> isComplete(surveyDate, sortedCounts, today))
                .collect(Collectors.toUnmodifiableSet());
    }

    private static boolean isComplete(
            LocalDate surveyDate, NavigableMap<LocalDate, Integer> storeCounts, LocalDate today) {
        if (!surveyDate.isAfter(today.minusDays(COLLECTING_DAYS))) {
            return true;
        }
        int usualCount =
                storeCounts.subMap(surveyDate.minusDays(COMPARED_DAYS), true, surveyDate, false).values().stream()
                        .mapToInt(Integer::intValue)
                        .max()
                        .orElse(0);
        return storeCounts.get(surveyDate) >= usualCount * COMPLETE_RATIO;
    }
}
