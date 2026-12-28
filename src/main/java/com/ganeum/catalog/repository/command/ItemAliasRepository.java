package com.ganeum.catalog.repository.command;

import com.ganeum.catalog.entity.ItemAlias;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ItemAliasRepository extends JpaRepository<ItemAlias, Long> {

    Optional<ItemAlias> findByIdAndItemId(long id, long itemId);

    boolean existsByItemIdAndAlias(long itemId, String alias);
}
