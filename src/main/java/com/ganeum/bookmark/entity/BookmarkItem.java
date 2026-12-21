package com.ganeum.bookmark.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "bookmark_item")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class BookmarkItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long accountId;

    private Long itemId;

    private BigDecimal sizeAmount;

    private String sizeUnit;

    @JdbcTypeCode(SqlTypes.SMALLINT)
    private int quantity;

    private Instant createdAt;

    public static BookmarkItem create(
            long accountId, long itemId, BigDecimal sizeAmount, String sizeUnit, int quantity, Instant createdAt) {
        BookmarkItem bookmark = new BookmarkItem();
        bookmark.accountId = accountId;
        bookmark.itemId = itemId;
        bookmark.sizeAmount = sizeAmount;
        bookmark.sizeUnit = sizeUnit;
        bookmark.quantity = quantity;
        bookmark.createdAt = createdAt;
        return bookmark;
    }

    public boolean isOwnedBy(long accountId) {
        return this.accountId == accountId;
    }
}
