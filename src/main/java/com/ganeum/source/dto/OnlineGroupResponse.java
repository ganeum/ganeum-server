package com.ganeum.source.dto;

import java.util.List;

public record OnlineGroupResponse(
        String id,
        String name,
        String size,
        long itemId,
        int listingCount,
        Integer checkCount,
        int packCount,
        String reason,
        List<Listing> listings,
        List<Product> products) {

    public record Listing(String id, String name, Integer packCount, int price, boolean included) {}

    public record Product(long id, String name) {}
}
