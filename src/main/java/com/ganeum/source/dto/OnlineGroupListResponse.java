package com.ganeum.source.dto;

import java.util.List;

public record OnlineGroupListResponse(List<Group> items, String nextCursor, int totalCount) {

    /** @param checkCount 판정 기록이 생기기 전까지 늘 null이다. */
    public record Group(String id, String name, String size, long itemId, int listingCount, Integer checkCount) {}
}
