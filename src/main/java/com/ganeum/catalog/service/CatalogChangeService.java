package com.ganeum.catalog.service;

import com.ganeum.catalog.dto.CatalogChangeListResponse;
import com.ganeum.catalog.dto.CatalogChangeListResponse.Change;
import com.ganeum.catalog.entity.CatalogTargetType;
import com.ganeum.catalog.repository.query.CatalogChangeQueryRepository;
import com.ganeum.global.pagination.IdCursor;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CatalogChangeService {

    private final CatalogChangeQueryRepository catalogChangeQueryRepository;

    // 한 개 더 읽어서 다음 페이지가 있는지 안다.
    @Transactional(readOnly = true)
    public CatalogChangeListResponse getChanges(CatalogTargetType targetType, Long itemId, String cursor, int limit) {
        List<Change> fetchedChanges =
                catalogChangeQueryRepository.findPage(targetType, itemId, IdCursor.decode(cursor), limit + 1);
        if (fetchedChanges.size() <= limit) {
            return new CatalogChangeListResponse(fetchedChanges, null);
        }
        List<Change> pageChanges = fetchedChanges.subList(0, limit);
        return new CatalogChangeListResponse(
                pageChanges, IdCursor.encode(pageChanges.getLast().id()));
    }
}
