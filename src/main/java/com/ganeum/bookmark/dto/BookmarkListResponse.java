package com.ganeum.bookmark.dto;

import java.util.List;

public record BookmarkListResponse(List<BookmarkResponse> items, String nextCursor) {}
