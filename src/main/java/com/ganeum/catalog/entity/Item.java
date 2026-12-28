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

    public static Item create(
            long id,
            long categoryId,
            String sourceName,
            String displayName,
            JudgeSource judgeSource,
            String standardPack,
            String iconKey,
            TrendSource trendSource) {
        Item item = new Item();
        item.id = id;
        item.categoryId = categoryId;
        item.sourceName = sourceName;
        item.displayName = displayName;
        item.judgeSource = judgeSource;
        item.standardPack = standardPack;
        item.iconKey = iconKey;
        item.trendSource = trendSource;
        return item;
    }

    public void rename(String displayName) {
        this.displayName = displayName;
    }

    // DB에서 읽은 값은 소수 둘째 자리까지 있다. 자릿수를 맞추지 않으면 100과 100.00이 다른 값으로 기록된다.
    public void changeCompareBasis(BigDecimal amount, CompareUnit unit, String label) {
        this.compareAmount = amount.setScale(2);
        this.compareUnit = unit;
        this.compareLabel = label;
    }

    public void changeIconKey(String iconKey) {
        this.iconKey = iconKey;
    }

    public void changeTrendSource(TrendSource trendSource) {
        this.trendSource = trendSource;
    }

    public void changeRetired(boolean retired) {
        this.retired = retired;
    }
}
