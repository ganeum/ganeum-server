package com.ganeum.catalog.repository.command;

import com.ganeum.catalog.entity.Item;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ItemRepository extends JpaRepository<Item, Long> {

    Optional<Item> findFirstByOrderByIdDesc();

    boolean existsBySourceName(String sourceName);
}
