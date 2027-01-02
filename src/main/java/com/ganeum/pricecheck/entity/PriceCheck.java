package com.ganeum.pricecheck.entity;

import com.ganeum.pricecheck.judgment.JudgmentSource;
import com.ganeum.pricecheck.judgment.Verdict;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "price_check")
@Getter
@Builder
@NoArgsConstructor(access = AccessLevel.PROTECTED)
@AllArgsConstructor(access = AccessLevel.PRIVATE)
public class PriceCheck {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private long accountId;

    private long itemId;

    private Long productId;

    @Enumerated(EnumType.STRING)
    private CheckVia via;

    private boolean notListed;

    private String recordName;

    private int inputPrice;

    @Enumerated(EnumType.STRING)
    private PriceLabel priceLabel;

    private BigDecimal sizeAmount;

    private String sizeUnit;

    @JdbcTypeCode(SqlTypes.SMALLINT)
    private int quantity;

    @Enumerated(EnumType.STRING)
    private PriceCheckStatus status;

    @Enumerated(EnumType.STRING)
    private JudgmentSource primarySource;

    @Enumerated(EnumType.STRING)
    private Verdict verdict;

    private String unitLabel;

    private BigDecimal userUnitPrice;

    private BigDecimal basisUnitPrice;

    @JdbcTypeCode(SqlTypes.JSON)
    private String result;

    private Instant createdAt;
}
