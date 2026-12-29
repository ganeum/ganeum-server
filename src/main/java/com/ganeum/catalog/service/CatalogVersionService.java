package com.ganeum.catalog.service;

import com.ganeum.catalog.entity.CatalogVersion;
import com.ganeum.catalog.repository.command.CatalogVersionRepository;
import com.ganeum.catalog.repository.query.CatalogVersionQueryRepository;
import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import java.time.Clock;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CatalogVersionService {

    public static final String HEADER = "X-Catalog-Version";

    private final CatalogVersionRepository catalogVersionRepository;
    private final CatalogVersionQueryRepository catalogVersionQueryRepository;
    private final Clock clock;

    @Transactional(readOnly = true)
    public String currentVersion() {
        return catalogVersionQueryRepository
                .findLatestVersion()
                .orElseThrow(() -> new ApiException(ErrorCode.DATA_UNAVAILABLE, "카탈로그를 불러올 수 없어요. 잠시 후 다시 시도해 주세요."));
    }

    @Transactional(propagation = Propagation.MANDATORY)
    public String raise() {
        // 수를 세는 jOOQ가 JPA로 바꾼 것까지 읽으려면 먼저 DB에 보내야 한다.
        catalogVersionRepository.flush();
        String version = UUID.randomUUID().toString();
        catalogVersionRepository.save(CatalogVersion.create(
                version,
                catalogVersionQueryRepository.countActiveItems(),
                catalogVersionQueryRepository.countActiveProducts(),
                clock.instant()));
        return version;
    }
}
