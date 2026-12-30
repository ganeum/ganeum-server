package com.ganeum.source.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record ItemTrendResponse(
        Kind kind, String title, String unitLabel, String source, List<Point> points, BigDecimal changePct) {

    public enum Kind {
        PRICE,
        INDEX,
        NONE
    }

    public record Point(LocalDate date, BigDecimal value) {}
}
