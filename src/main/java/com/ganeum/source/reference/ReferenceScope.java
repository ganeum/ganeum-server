package com.ganeum.source.reference;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

public record ReferenceScope(LocalDate from, LocalDate to, Set<Long> itemIds) {

    public static ReferenceScope ofEveryItem(LocalDate from, LocalDate to) {
        return new ReferenceScope(from, to, Set.of());
    }

    public static ReferenceScope ofItems(Set<Long> itemIds, LocalDate from, LocalDate to) {
        return new ReferenceScope(from, to, itemIds);
    }

    public boolean isEveryItem() {
        return itemIds.isEmpty();
    }

    public ReferenceScope widen(LocalDate from, LocalDate to) {
        return new ReferenceScope(earlier(this.from, from), later(this.to, to), itemIds);
    }

    // 최근 달부터 계산해야, 도중에 멈췄을 때 다음 수집이 처음부터 다시 계산한다.
    public List<ReferenceScope> splitByMonth() {
        return Stream.iterate(
                        YearMonth.from(from), month -> !month.isAfter(YearMonth.from(to)), month -> month.plusMonths(1))
                .map(month ->
                        new ReferenceScope(later(from, month.atDay(1)), earlier(to, month.atEndOfMonth()), itemIds))
                .toList()
                .reversed();
    }

    private static LocalDate later(LocalDate first, LocalDate second) {
        if (first.isAfter(second)) {
            return first;
        }
        return second;
    }

    private static LocalDate earlier(LocalDate first, LocalDate second) {
        if (first.isBefore(second)) {
            return first;
        }
        return second;
    }
}
