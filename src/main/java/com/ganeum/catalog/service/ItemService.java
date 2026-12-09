package com.ganeum.catalog.service;

import com.ganeum.catalog.dto.ItemListResponse;
import com.ganeum.catalog.dto.ItemResponse;
import com.ganeum.catalog.entity.Item;
import com.ganeum.catalog.repository.ItemRepository;
import com.ganeum.catalog.repository.projection.ItemProductCount;
import com.ganeum.global.pagination.IdCursor;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Limit;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class ItemService {

    private final ItemRepository itemRepository;

    // 한 개 더 읽어서 다음 페이지가 있는지 안다.
    @Transactional(readOnly = true)
    public ItemListResponse getItems(Long categoryId, String cursor, int limit) {
        List<Item> fetchedItems = itemRepository.findPage(categoryId, IdCursor.decode(cursor), Limit.of(limit + 1));
        if (fetchedItems.isEmpty()) {
            return new ItemListResponse(List.of(), null);
        }
        List<Item> pageItems = fetchedItems.subList(0, Math.min(fetchedItems.size(), limit));

        Map<Long, Long> productCounts =
                itemRepository.countProducts(pageItems.stream().map(Item::getId).toList()).stream()
                        .collect(Collectors.toMap(ItemProductCount::itemId, ItemProductCount::productCount));
        List<ItemResponse> itemResponses = pageItems.stream()
                .map(item -> ItemResponse.of(item, productCounts.getOrDefault(item.getId(), 0L)))
                .toList();

        if (fetchedItems.size() <= limit) {
            return new ItemListResponse(itemResponses, null);
        }
        return new ItemListResponse(
                itemResponses, IdCursor.encode(pageItems.getLast().getId()));
    }
}
