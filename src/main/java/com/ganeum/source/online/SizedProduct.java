package com.ganeum.source.online;

import com.ganeum.catalog.AmountUnit;
import com.ganeum.catalog.ProductName;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

/** @param amount 전체 용량이 아니라 한 개 용량 */
public record SizedProduct(
        long id,
        long itemId,
        String cleanName,
        List<String> nameWords,
        BigDecimal amount,
        AmountUnit unit,
        int packCount) {

    public static SizedProduct of(
            long id, long itemId, String name, BigDecimal amount, AmountUnit unit, int packCount) {
        ProductName productName = ProductName.of(name);
        List<String> nameWords = productName.words().stream()
                .map(ListingNameReader::clean)
                .filter(word -> !word.isEmpty())
                // 「라면」을 먼저 지우면 「신라면」을 찾지 못한다.
                .sorted(Comparator.comparingInt(String::length).reversed())
                .toList();
        return new SizedProduct(
                id, itemId, ListingNameReader.clean(productName.cleanName()), nameWords, amount, unit, packCount);
    }

    /** 「【동원】 황도 슬라이스」와 「【리치스】 황도 슬라이스」가 한 묶음에 섞이지 않게 브랜드를 이름에 넣는다. */
    public static ListingName addMarkedBrand(ListingName name, String listingName, List<SizedProduct> products) {
        if (products.stream().anyMatch(product -> product.isNamedIn(name))) {
            return name;
        }
        return KnownBrands.findMarkedIn(listingName)
                .map(name::withBrand)
                .filter(brandedName -> brandedName.displayName().length() <= ListingNameReader.MAX_NAME_LENGTH)
                .filter(brandedName -> products.stream()
                        .anyMatch(product -> product.isSameSize(brandedName) && product.isNamedIn(brandedName)))
                .orElse(name);
    }

    /** 「맛있는라면 575g」처럼 묶음 전체의 무게만 적은 판매글을 115g 5개로 읽는다. */
    public static ListingName splitWholePack(ListingName name, List<SizedProduct> products) {
        List<SizedProduct> namesakes =
                products.stream().filter(product -> product.isNamedIn(name)).toList();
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

    /** 「참깨라면」과 「참깨라면 컵」의 이름이 모두 들어 있으면 「참깨라면 컵」만 남긴다. */
    public static List<SizedProduct> findMostSpecific(List<SizedProduct> products) {
        return products.stream()
                .filter(product -> products.stream().noneMatch(product::isLessSpecificThan))
                .toList();
    }

    private boolean isLessSpecificThan(SizedProduct other) {
        return other.nameWords.size() > nameWords.size() && other.nameWords.containsAll(nameWords);
    }

    /** 다른 맛이나 종류를 뜻하는 말을 모두 적어 둘 수는 없어서, 남은 말이 전부 아는 말일 때만 같은 상품으로 본다. */
    public boolean isNamedIn(ListingName listingName) {
        if (nameWords.isEmpty() || !nameWords.stream().allMatch(listingName.cleanName()::contains)) {
            return false;
        }
        String extraWords = withoutNameWords(listingName.cleanName());
        return PlainWords.isAllOf(extraWords)
                || KnownBrands.findMakersOf(cleanName).stream()
                        // 「매일유업 매일 우유」는 제조사부터, 「오뚜기 오뚜기밥」은 상품 이름부터 지워야 남는 글자가 없다.
                        .anyMatch(maker -> PlainWords.isAllOf(extraWords.replace(maker, " "))
                                || PlainWords.isAllOf(
                                        withoutNameWords(listingName.cleanName().replace(maker, " "))));
    }

    private String withoutNameWords(String text) {
        String remainingText = text;
        for (String nameWord : nameWords) {
            remainingText = remainingText.replace(nameWord, " ");
        }
        return remainingText;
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
