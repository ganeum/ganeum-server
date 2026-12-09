package com.ganeum.catalog.service;

import com.ganeum.catalog.dto.ItemListResponse;
import com.ganeum.catalog.dto.ItemResponse;
import com.ganeum.catalog.repository.query.ItemQueryRepository;
import com.ganeum.global.pagination.IdCursor;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ItemService {

    private final ItemQueryRepository itemQueryRepository;

    // 한 개 더 읽어서 다음 페이지가 있는지 안다.
    @Transactional(readOnly = true)
    public ItemListResponse getItems(Long categoryId, String cursor, int limit) {
        List<ItemResponse> fetchedItems = itemQueryRepository.findPage(categoryId, IdCursor.decode(cursor), limit + 1);
        if (fetchedItems.size() <= limit) {
            return new ItemListResponse(fetchedItems, null);
        }
        List<ItemResponse> pageItems = fetchedItems.subList(0, limit);
        return new ItemListResponse(
                pageItems, IdCursor.encode(pageItems.getLast().id()));
    }
}
