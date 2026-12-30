package com.ganeum.source.reference;

import java.math.BigDecimal;
import java.time.LocalDate;

public record TrendPoint(long itemId, LocalDate date, BigDecimal value) {}
