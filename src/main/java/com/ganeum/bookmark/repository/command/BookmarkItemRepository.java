package com.ganeum.bookmark.repository.command;

import com.ganeum.bookmark.entity.BookmarkItem;
import java.math.BigDecimal;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface BookmarkItemRepository extends JpaRepository<BookmarkItem, Long> {

    Optional<BookmarkItem> findByAccountIdAndItemIdAndSizeAmountAndSizeUnitAndQuantity(
            long accountId, long itemId, BigDecimal sizeAmount, String sizeUnit, int quantity);
}
