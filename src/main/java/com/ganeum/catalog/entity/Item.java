package com.ganeum.catalog.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.math.BigDecimal;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 품목 id는 카탈로그 번호라 AI를 사용 X
 */
@Entity
@Table(name = "item")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Item {

    @Id
    private Long id;

    private Long categoryId;

    private String sourceName;

    private String displayName;

    @Enumerated(EnumType.STRING)
    private JudgeSource judgeSource;

    private BigDecimal compareAmount;

    @Enumerated(EnumType.STRING)
    private CompareUnit compareUnit;

    private String compareLabel;

    private String standardPack;

    private String iconKey;

    @Enumerated(EnumType.STRING)
    private TrendSource trendSource;

    private boolean retired;
}
