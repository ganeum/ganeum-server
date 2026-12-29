package com.ganeum.catalog.repository.command;

import com.ganeum.catalog.ProductSource;
import com.ganeum.catalog.entity.ProductSourceCode;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductSourceCodeRepository extends JpaRepository<ProductSourceCode, Long> {

    boolean existsByProductIdAndSourceAndCodeAndGrade(long productId, ProductSource source, String code, String grade);
}
