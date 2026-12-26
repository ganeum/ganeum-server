package com.ganeum.catalog.repository.command;

import com.ganeum.catalog.entity.CatalogChange;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CatalogChangeRepository extends JpaRepository<CatalogChange, Long> {}
