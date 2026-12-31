package com.ganeum.source.online;

import com.ganeum.catalog.AmountUnit;
import java.math.BigDecimal;
import java.util.List;

/** @param amount 전체 용량이 아니라 한 개 용량 */
public record SizedProduct(long id, long itemId, String cleanName, BigDecimal amount, AmountUnit unit, int packCount) {

    /** 「맛있는라면 575g」처럼 묶음 전체의 무게만 적은 판매글을 115g 5개로 읽는다. */
    public static ListingName splitWholePack(ListingName name, List<SizedProduct> products) {
        List<SizedProduct> namesakes = products.stream()
                .filter(product -> name.isNameOf(product.cleanName()))
                .toList();
        if (namesakes.stream().anyMatch(product -> product.isSameSize(name))) {
            return name;
        }
        return namesakes.stream()
                // 「536g(4입)」의 536g은 네 개의 무게일 수도, 한 개의 무게일 수도 있다.
                .filter(product -> product.isWholePackOf(name) && product.packCount() != name.packCount())
                .findFirst()
                .map(product -> name.splitInto(product.amount(), product.packCount()))
                .orElse(name);
    }

    public boolean isSameSize(ListingName name) {
        return unit == name.unit() && amount.compareTo(name.amount()) == 0;
    }

    // 참가격의 「신라면(5개입)」은 용량이 5개로만 적혀 있어서, 나누면 한 개에 1개가 된다.
    public boolean hasNoPieceSize() {
        return unit == AmountUnit.EA && amount.compareTo(BigDecimal.ONE) == 0;
    }

    public boolean isWholePackOf(ListingName name) {
        return packCount > 1
                && unit == name.unit()
                && amount.multiply(BigDecimal.valueOf(packCount)).compareTo(name.amount()) == 0;
    }
}
