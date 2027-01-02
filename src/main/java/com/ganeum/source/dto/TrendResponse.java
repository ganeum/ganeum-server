package com.ganeum.source.dto;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.util.List;

public record TrendResponse(
        Kind kind, String title, String unitLabel, String source, List<Point> points, BigDecimal changePct) {

    private static final BigDecimal PERCENT = BigDecimal.valueOf(100);

    public enum Kind {
        PRICE,
        INDEX,
        NONE
    }

    public record Point(LocalDate date, BigDecimal value) {

        private Point roundToWon() {
            return new Point(date, value.setScale(0, RoundingMode.HALF_UP));
        }
    }

    public static TrendResponse ofPrices(String title, String compareLabel, String source, List<Point> points) {
        return new TrendResponse(
                Kind.PRICE,
                title,
                compareLabel + "당",
                source,
                points.stream().map(Point::roundToWon).toList(),
                changePercentOf(points));
    }

    public static TrendResponse ofIndex(String title, String source, List<Point> points) {
        return new TrendResponse(Kind.INDEX, title, null, source, points, changePercentOf(points));
    }

    public static TrendResponse none(String title) {
        return new TrendResponse(Kind.NONE, title, null, null, List.of(), null);
    }

    private static BigDecimal changePercentOf(List<Point> points) {
        if (points.size() < 2) {
            return null;
        }
        BigDecimal first = points.getFirst().value();
        BigDecimal last = points.getLast().value();
        return last.subtract(first).multiply(PERCENT).divide(first, 1, RoundingMode.HALF_UP);
    }
}
