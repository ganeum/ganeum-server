package com.ganeum.catalog.repository.command;

import com.ganeum.catalog.entity.CatalogVersion;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CatalogVersionRepository extends JpaRepository<CatalogVersion, Long> {}
