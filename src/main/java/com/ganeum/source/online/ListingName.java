package com.ganeum.source.online;

import com.ganeum.catalog.AmountUnit;
import java.math.BigDecimal;

/** @param amount 전체 용량이 아니라 한 개 용량 */
public record ListingName(String cleanName, String displayName, BigDecimal amount, AmountUnit unit, int packCount) {

    ListingName withBrand(String brand) {
        return new ListingName(
                ListingNameReader.clean(brand) + cleanName, brand + " " + displayName, amount, unit, packCount);
    }

    ListingName splitInto(BigDecimal pieceAmount, int pieceCount) {
        return new ListingName(cleanName, displayName, pieceAmount, unit, packCount * pieceCount);
    }
}
