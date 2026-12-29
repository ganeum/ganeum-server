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
import java.math.RoundingMode;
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
        product.changeDetails(details);
        product.createdAt = createdAt;
        return product;
    }

    public boolean update(ProductDetails details) {
        String before = describe();
        changeDetails(details);
        retired = false;
        return !before.equals(describe());
    }

    public void retire() {
        retired = true;
    }

    private void changeDetails(ProductDetails details) {
        itemId = details.itemId();
        name = details.name();
        cleanName = ProductName.of(details.name()).cleanName();
        specLabel = details.specLabel();
        amount = withScale(details.amount());
        amountUnit = details.amountUnit();
        packCount = details.packCount();
    }

    private String describe() {
        return String.join(
                "|",
                String.valueOf(itemId),
                name,
                specLabel,
                String.valueOf(amount),
                String.valueOf(amountUnit),
                String.valueOf(packCount),
                String.valueOf(retired));
    }

    // DB의 자릿수와 맞추지 않으면 100과 100.00을 다른 값으로 보고 날마다 고친다.
    private static BigDecimal withScale(BigDecimal amount) {
        if (amount == null) {
            return null;
        }
        return amount.setScale(2, RoundingMode.HALF_UP);
    }
}
