package com.ganeum.bookmark.repository.query;

import com.ganeum.bookmark.dto.BookmarkType;
import java.math.BigDecimal;
import java.time.Instant;

public record BookmarkDetail(
        BookmarkType type,
        long id,
        long itemId,
        String itemName,
        String itemIconKey,
        String compareUnit,
        String compareLabel,
        Long productId,
        String productName,
        BigDecimal sizeAmount,
        String sizeUnit,
        int quantity,
        boolean retired,
        Instant createdAt) {}
