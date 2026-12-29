package com.ganeum.source.dto;

import com.ganeum.source.dto.OnlineGroupResponse.Product;
import java.util.List;

public record LinkedOnlineGroupListResponse(List<Group> items, String nextCursor, int totalCount) {

    public record Group(String id, String name, String size, long itemId, int listingCount, Product product) {}
}
