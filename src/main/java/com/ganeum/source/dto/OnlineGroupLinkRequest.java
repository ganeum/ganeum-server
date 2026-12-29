package com.ganeum.source.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record OnlineGroupLinkRequest(
        Long productId, @NotEmpty List<@Valid @NotNull LinkedListing> listings) {

    @AssertTrue(message = "판매글을 하나 이상 골라 주세요.")
    boolean isAnyListingIncluded() {
        return listings == null || listings.stream().anyMatch(listing -> listing != null && listing.included());
    }

    public record LinkedListing(
            @NotNull Long id, @Min(1) @Max(1000) Integer packCount, boolean included) {

        @AssertTrue(message = "묶음 수를 적어 주세요.")
        boolean isPackCountPresent() {
            return !included || packCount != null;
        }
    }
}
