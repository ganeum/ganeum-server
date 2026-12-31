package com.ganeum.source.online;

import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Stream;

final class KnownBrands {

    private static final Pattern MARK = Pattern.compile("【([^】]*)】");
    private static final List<List<String>> BRANDS = WordFile.read("/online-brands.txt");

    private KnownBrands() {}

    static long countIn(String cleanName) {
        return findBrandsIn(cleanName).size();
    }

    static List<String> findMakersOf(String productCleanName) {
        List<List<String>> productBrands = findBrandsIn(productCleanName);
        if (productBrands.isEmpty()) {
            productBrands = BRANDS;
        }
        return productBrands.stream().map(List::getFirst).toList();
    }

    /** 【】에는 브랜드 대신 판매자 이름도 적혀 있어서 아는 브랜드만 고른다. */
    static Optional<String> findMarkedIn(String listingName) {
        return marksIn(listingName)
                .map(String::strip)
                .filter(mark ->
                        BRANDS.stream().anyMatch(brandNames -> brandNames.contains(ListingNameReader.clean(mark))))
                .findFirst();
    }

    static Stream<String> marksIn(String listingName) {
        return MARK.matcher(listingName).results().map(mark -> mark.group(1));
    }

    private static List<List<String>> findBrandsIn(String cleanName) {
        return BRANDS.stream()
                .filter(brandNames -> brandNames.stream().anyMatch(cleanName::contains))
                .toList();
    }
}
