package com.ganeum.catalog.service;

import com.ganeum.catalog.dto.AdminCategoryListResponse;
import com.ganeum.catalog.dto.AdminItemListResponse;
import com.ganeum.catalog.dto.AdminItemListResponse.ItemSummary;
import com.ganeum.catalog.repository.query.AdminItemQueryRepository;
import com.ganeum.catalog.repository.query.CategoryQueryRepository;
import com.ganeum.global.pagination.IdCursor;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class AdminCatalogService {

    private final CategoryQueryRepository categoryQueryRepository;
    private final AdminItemQueryRepository adminItemQueryRepository;

    public AdminCategoryListResponse getCategories() {
        return new AdminCategoryListResponse(categoryQueryRepository.findAllWithItemCount());
    }

    // 한 개 더 읽어서 다음 페이지가 있는지 안다.
    public AdminItemListResponse getItems(String cursor, int limit) {
        List<ItemSummary> fetchedItems = adminItemQueryRepository.findPage(IdCursor.decode(cursor), limit + 1);
        if (fetchedItems.size() <= limit) {
            return new AdminItemListResponse(fetchedItems, null);
        }
        List<ItemSummary> pageItems = fetchedItems.subList(0, limit);
        return new AdminItemListResponse(
                pageItems, IdCursor.encode(pageItems.getLast().id()));
    }
}
