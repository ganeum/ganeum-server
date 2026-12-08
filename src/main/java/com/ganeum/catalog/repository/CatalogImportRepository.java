package com.ganeum.catalog.repository;

import com.ganeum.catalog.entity.CatalogImport;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CatalogImportRepository extends JpaRepository<CatalogImport, Long> {

    Optional<CatalogImport> findTopByOrderByIdDesc();
}
