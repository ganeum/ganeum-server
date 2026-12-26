package com.ganeum.catalog.repository.command;

import com.ganeum.catalog.entity.ItemSource;
import com.ganeum.catalog.entity.ItemSourceCode;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ItemSourceCodeRepository extends JpaRepository<ItemSourceCode, Long> {

    Optional<ItemSourceCode> findByIdAndItemId(long id, long itemId);

    Optional<ItemSourceCode> findByItemIdAndSourceAndCode(long itemId, ItemSource source, String code);
}
