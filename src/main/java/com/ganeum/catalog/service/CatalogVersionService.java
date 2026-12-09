package com.ganeum.catalog.service;

import com.ganeum.catalog.entity.CatalogImport;
import com.ganeum.catalog.repository.CatalogImportRepository;
import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CatalogVersionService {

    public static final String HEADER = "X-Catalog-Version";

    private final CatalogImportRepository catalogImportRepository;

    @Transactional(readOnly = true)
    public String currentVersion() {
        return catalogImportRepository
                .findTopByOrderByIdDesc()
                .map(CatalogImport::getVersion)
                .orElseThrow(() -> new ApiException(ErrorCode.DATA_UNAVAILABLE, "카탈로그를 불러올 수 없어요. 잠시 후 다시 시도해 주세요."));
    }
}
