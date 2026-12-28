package com.ganeum.catalog.repository.command;

import com.ganeum.catalog.entity.Category;
import jakarta.persistence.LockModeType;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;

public interface CategoryRepository extends JpaRepository<Category, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    Optional<Category> findFirstByOrderById();

    Optional<Category> findFirstByOrderByIdDesc();
}
