package com.ganeum.catalog.service;

import com.ganeum.catalog.entity.CatalogImport;
import com.ganeum.catalog.repository.CatalogImportRepository;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** 카탈로그 응답에 붙이는 버전. 앱은 이 값이 저장해 둔 값과 같으면 받아 둔 카탈로그를 그대로 쓴다. */
@Service
@RequiredArgsConstructor
public class CatalogVersionService {

    public static final String HEADER = "X-Catalog-Version";

    private final CatalogImportRepository catalogImportRepository;

    @Transactional(readOnly = true)
    public Optional<String> currentVersion() {
        return catalogImportRepository.findTopByOrderByIdDesc().map(CatalogImport::getVersion);
    }
}
