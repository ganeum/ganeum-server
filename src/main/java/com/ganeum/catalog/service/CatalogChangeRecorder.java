package com.ganeum.catalog.service;

import com.ganeum.catalog.entity.CatalogChange;
import com.ganeum.catalog.entity.CatalogChangeAction;
import com.ganeum.catalog.entity.CatalogTargetType;
import com.ganeum.catalog.entity.CatalogVersion;
import com.ganeum.catalog.repository.command.CatalogChangeRepository;
import com.ganeum.catalog.repository.command.CatalogVersionRepository;
import com.ganeum.catalog.repository.query.CatalogVersionQueryRepository;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

/** 카탈로그의 변경 기록과 새 버전을 함께 남긴다. 둘 중 하나라도 실패하면 변경도 취소되어야 하므로 같은 트랜잭션에서 부른다. */
@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class CatalogChangeRecorder {

    private final CatalogChangeRepository catalogChangeRepository;
    private final CatalogVersionRepository catalogVersionRepository;
    private final CatalogVersionQueryRepository catalogVersionQueryRepository;
    private final JsonMapper jsonMapper;
    private final Clock clock;

    /** 엔티티를 바꾸기 전에 불러서 {@link #recordUpdate}에 넘긴다. */
    public String snapshot(Object catalogEntity) {
        return jsonMapper.writeValueAsString(catalogEntity);
    }

    public void recordCreate(long adminId, CatalogTargetType targetType, long targetId, Object created) {
        record(adminId, targetType, targetId, CatalogChangeAction.CREATE, null, snapshot(created));
    }

    // 값이 그대로면 버전을 올리지 않는다. 올리면 모든 앱이 똑같은 카탈로그를 다시 받는다.
    public void recordUpdate(
            long adminId, CatalogTargetType targetType, long targetId, String beforeValue, Object updated) {
        String afterValue = snapshot(updated);
        if (!afterValue.equals(beforeValue)) {
            record(adminId, targetType, targetId, CatalogChangeAction.UPDATE, beforeValue, afterValue);
        }
    }

    public void recordDelete(long adminId, CatalogTargetType targetType, long targetId, Object deleted) {
        record(adminId, targetType, targetId, CatalogChangeAction.DELETE, snapshot(deleted), null);
    }

    private void record(
            long adminId,
            CatalogTargetType targetType,
            long targetId,
            CatalogChangeAction action,
            String beforeValue,
            String afterValue) {
        String version = UUID.randomUUID().toString();
        Instant changedAt = clock.instant();
        // 아래 품목 수는 jOOQ로 세므로, JPA로 바꾼 것을 먼저 DB에 보내야 이번 변경까지 센다.
        catalogChangeRepository.saveAndFlush(CatalogChange.create(
                adminId, version, targetType, targetId, action, beforeValue, afterValue, changedAt));
        catalogVersionRepository.save(CatalogVersion.create(
                version,
                catalogVersionQueryRepository.countActiveItems(),
                catalogVersionQueryRepository.countActiveProducts(),
                changedAt));
    }
}
