package com.ganeum.bookmark.repository.query;

import java.math.BigDecimal;
import java.time.Instant;

public record BookmarkProductDetail(
        long id,
        long productId,
        String productName,
        BigDecimal amount,
        String amountUnit,
        long itemId,
        String itemName,
        String itemIconKey,
        int quantity,
        boolean retired,
        Instant createdAt) {}
