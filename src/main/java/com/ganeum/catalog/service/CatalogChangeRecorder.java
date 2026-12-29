package com.ganeum.catalog.service;

import com.ganeum.catalog.entity.CatalogChange;
import com.ganeum.catalog.entity.CatalogChangeAction;
import com.ganeum.catalog.entity.CatalogTargetType;
import com.ganeum.catalog.repository.command.CatalogChangeRepository;
import java.time.Clock;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
public class CatalogChangeRecorder {

    private final CatalogChangeRepository catalogChangeRepository;
    private final CatalogVersionService catalogVersionService;
    private final JsonMapper jsonMapper;
    private final Clock clock;

    /** 엔티티를 바꾸기 전에 불러서 {@link #recordUpdate}에 넘긴다. */
    public String snapshot(Object catalogEntity) {
        return jsonMapper.writeValueAsString(catalogEntity);
    }

    public void recordCreate(long adminId, CatalogTargetType targetType, long targetId, Object created) {
        record(adminId, targetType, targetId, CatalogChangeAction.CREATE, null, snapshot(created));
    }

    // 값이 같을 때 버전을 올리면 모든 앱이 카탈로그를 다시 받는다.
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
        catalogChangeRepository.save(CatalogChange.create(
                adminId,
                catalogVersionService.raise(),
                targetType,
                targetId,
                action,
                beforeValue,
                afterValue,
                clock.instant()));
    }
}
