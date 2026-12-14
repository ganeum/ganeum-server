package com.ganeum.bookmark.repository.query;

import java.math.BigDecimal;

public record BookmarkProductTarget(
        long id, String name, BigDecimal amount, String amountUnit, long itemId, String itemName, String itemIconKey) {}
