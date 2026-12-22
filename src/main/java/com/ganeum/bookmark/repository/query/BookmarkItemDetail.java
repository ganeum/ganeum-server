package com.ganeum.bookmark.repository.query;

import java.math.BigDecimal;
import java.time.Instant;

public record BookmarkItemDetail(
        long id,
        long itemId,
        String itemName,
        String itemIconKey,
        String compareUnit,
        String compareLabel,
        BigDecimal sizeAmount,
        String sizeUnit,
        int quantity,
        boolean retired,
        Instant createdAt) {}
