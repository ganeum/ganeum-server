package com.ganeum.catalog.entity;

import com.ganeum.catalog.AmountUnit;
import com.ganeum.catalog.ProductDetails;
import com.ganeum.catalog.ProductName;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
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
@Table(name = "product")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Product {

    @Id
    private Long id;

    private Long itemId;

    @Enumerated(EnumType.STRING)
    private ProductOrigin origin;

    private String sourceKey;

    private String name;

    private String cleanName;

    private String specLabel;

    private BigDecimal amount;

    @Enumerated(EnumType.STRING)
    private AmountUnit amountUnit;

    @JdbcTypeCode(SqlTypes.SMALLINT)
    private int packCount;

    private boolean retired;

    private Instant createdAt;

    public static Product create(
            long id, ProductOrigin origin, String sourceKey, ProductDetails details, Instant createdAt) {
        Product product = new Product();
        product.id = id;
        product.origin = origin;
        product.sourceKey = sourceKey;
        product.itemId = details.itemId();
        product.name = details.name();
        product.cleanName = ProductName.of(details.name()).cleanName();
        product.specLabel = details.specLabel();
        product.amount = details.amount();
        product.amountUnit = details.amountUnit();
        product.packCount = details.packCount();
        product.createdAt = createdAt;
        return product;
    }
}
