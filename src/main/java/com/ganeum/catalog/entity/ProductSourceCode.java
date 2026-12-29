package com.ganeum.catalog.entity;

import com.ganeum.catalog.ProductSource;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;

@Entity
@Table(name = "product_source_code")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class ProductSourceCode {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    private Long productId;

    @Enumerated(EnumType.STRING)
    private ProductSource source;

    private String code;

    private String grade;

    public static ProductSourceCode create(long productId, ProductSource source, String code, String grade) {
        ProductSourceCode sourceCode = new ProductSourceCode();
        sourceCode.productId = productId;
        sourceCode.source = source;
        sourceCode.code = code;
        sourceCode.grade = grade;
        return sourceCode;
    }
}
