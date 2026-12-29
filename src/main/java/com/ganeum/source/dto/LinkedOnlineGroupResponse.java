package com.ganeum.source.dto;

import com.ganeum.source.dto.OnlineGroupResponse.Listing;
import com.ganeum.source.dto.OnlineGroupResponse.Product;
import java.util.List;

public record LinkedOnlineGroupResponse(
        String id, String name, String size, long itemId, int listingCount, Product product, List<Listing> listings) {}
