package com.ganeum.source.online;

import com.ganeum.catalog.AmountUnit;
import java.math.BigDecimal;

/** @param amount 전체 용량이 아니라 한 개 용량 */
public record ListingName(String cleanName, String displayName, BigDecimal amount, AmountUnit unit, int packCount) {

    /** 참가격의 「열라면」을 판매글에서는 「오뚜기 열라면」으로도 적는다. */
    public boolean isNameOf(String productName) {
        String productCleanName = ListingNameReader.clean(productName);
        if (!cleanName.endsWith(productCleanName)) {
            return false;
        }
        String prefix = cleanName.substring(0, cleanName.length() - productCleanName.length());
        return prefix.isEmpty() || KnownBrands.isMakerOf(prefix, productCleanName);
    }

    ListingName splitInto(BigDecimal pieceAmount, int pieceCount) {
        return new ListingName(cleanName, displayName, pieceAmount, unit, packCount * pieceCount);
    }
}
