package com.ganeum.catalog.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

/** 카테고리. id는 카탈로그 번호라 자동 번호를 쓰지 않는다. */
@Entity
@Table(name = "category")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class Category {

    @Id
    private Long id;

    private String name;

    @JdbcTypeCode(SqlTypes.SMALLINT)
    private int chipOrder;

    @Enumerated(EnumType.STRING)
    private JudgeSource judgeSource;

    private boolean retired;

    public static Category create(long id, String name, int chipOrder, JudgeSource judgeSource) {
        Category category = new Category();
        category.id = id;
        category.name = name;
        category.chipOrder = chipOrder;
        category.judgeSource = judgeSource;
        return category;
    }

    public void rename(String name) {
        this.name = name;
    }

    public void changeChipOrder(int chipOrder) {
        this.chipOrder = chipOrder;
    }

    public void changeRetired(boolean retired) {
        this.retired = retired;
    }
}
