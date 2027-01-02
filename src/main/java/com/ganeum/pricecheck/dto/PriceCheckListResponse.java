package com.ganeum.pricecheck.dto;

import com.ganeum.pricecheck.judgment.Verdict;
import java.time.Instant;
import java.util.List;

public record PriceCheckListResponse(List<PriceCheckSummary> items, String nextCursor) {

    public record PriceCheckSummary(
            long id, String label, PriceCheckResponse.Item item, int price, Verdict verdict, Instant createdAt) {}
}
