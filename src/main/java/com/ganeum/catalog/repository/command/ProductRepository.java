package com.ganeum.catalog.repository.command;

import com.ganeum.catalog.entity.Product;
import com.ganeum.catalog.entity.ProductOrigin;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ProductRepository extends JpaRepository<Product, Long> {

    Optional<Product> findFirstByOriginOrderByIdDesc(ProductOrigin origin);

    Optional<Product> findBySourceKey(String sourceKey);

    List<Product> findBySourceKeyStartingWithAndRetiredFalse(String sourceKeyPrefix);
}
