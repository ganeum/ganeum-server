package com.ganeum.bookmark.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "bookmark_product")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class BookmarkProduct {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long accountId;

    private Long productId;

    @JdbcTypeCode(SqlTypes.SMALLINT)
    private int quantity;

    private Instant createdAt;

    public static BookmarkProduct create(long accountId, long productId, int quantity, Instant createdAt) {
        BookmarkProduct bookmark = new BookmarkProduct();
        bookmark.accountId = accountId;
        bookmark.productId = productId;
        bookmark.quantity = quantity;
        bookmark.createdAt = createdAt;
        return bookmark;
    }

    public boolean isOwnedBy(long accountId) {
        return this.accountId == accountId;
    }
}
