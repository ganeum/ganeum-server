package com.ganeum.source.online;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum WaitingReason {
    NO_PIECE_SIZE("이름이 같은 상품이 있지만 한 개 용량인지 묶음 전체의 용량인지 몰라요. 묶음 수를 확인하고 연결해 주세요."),
    FEW_LISTINGS("판매글이 적어요."),
    KAMIS_ITEM("KAMIS 가격으로 판정하는 품목이라 어느 부위나 등급인지 확인해야 해요."),
    OTHER_UNIT("품목을 비교하는 단위와 용량의 단위가 달라요."),
    NO_ITEM_NAME("이름에 품목 이름이 없어서 다른 품목일 수 있어요."),
    OTHER_ITEM("다른 품목을 뜻하는 낱말이 있어요."),
    GENERIC_NAME("이름만으로는 어느 브랜드인지 알 수 없어요."),
    NO_BRAND("이름에 아는 브랜드가 없어서 어느 상품인지 확인해야 해요."),
    MANY_BRANDS("브랜드가 둘 이상 섞여 있어요."),
    MIXED_PRICE("한 개 값이 세 배 넘게 차이 나서 묶음 수를 잘못 읽었을 수 있어요."),
    REPEATED_LISTING("한 판매자가 번호만 바꿔 올린 글뿐이라 상품 이름을 믿기 어려워요."),
    REOPENED("관리자가 연결을 취소했어요."),
    NEEDS_APPROVAL("이름과 가격이 분명한 상품이에요. 맞으면 승인해 주세요.");

    /** 온라인 판정에 필요한 판매글 수와 같다. */
    public static final int MIN_LISTINGS = 5;

    private static final int MIN_NAME_LENGTH_BESIDE_ITEM = 2;
    // 실제 묶음의 95%는 한 개 값의 차이가 세 배보다 작다.
    private static final BigDecimal MAX_PRICE_RATIO = BigDecimal.valueOf(3);
    private static final Pattern BRAND = Pattern.compile("【([^】]*)】");

    private final String description;

    public static WaitingReason of(ItemCandidate item, ListingName name, List<GroupedListing> listings) {
        if (listings.size() < MIN_LISTINGS) {
            return FEW_LISTINGS;
        }
        if (item.judgedByKamis()) {
            return KAMIS_ITEM;
        }
        if (!item.isComparableIn(name.unit())) {
            return OTHER_UNIT;
        }
        if (!item.isNamedIn(name.cleanName())) {
            return NO_ITEM_NAME;
        }
        if (item.looksLikeOtherItem(name.cleanName())) {
            return OTHER_ITEM;
        }
        int lengthBesideItem =
                name.cleanName().length() - item.keywordIn(name.cleanName()).length();
        if (lengthBesideItem < MIN_NAME_LENGTH_BESIDE_ITEM) {
            return GENERIC_NAME;
        }
        List<String> listingNames = listings.stream().map(GroupedListing::name).toList();
        long brandCount = KnownBrands.countIn(name.cleanName());
        if (brandCount == 0) {
            return NO_BRAND;
        }
        if (brandCount > 1 || markedBrandsIn(listingNames).size() > 1) {
            return MANY_BRANDS;
        }
        if (hasMixedPrices(listings)) {
            return MIXED_PRICE;
        }
        long distinctNameCount = listingNames.stream()
                .map(ListingNameReader::withoutSellerMarks)
                .map(ListingNameReader::clean)
                .distinct()
                .count();
        if (distinctNameCount == 1) {
            return REPEATED_LISTING;
        }
        return NEEDS_APPROVAL;
    }

    private static boolean hasMixedPrices(List<GroupedListing> listings) {
        BigDecimal lowest = listings.stream()
                .map(GroupedListing::unitPrice)
                .min(Comparator.naturalOrder())
                .orElseThrow();
        BigDecimal highest = listings.stream()
                .map(GroupedListing::unitPrice)
                .max(Comparator.naturalOrder())
                .orElseThrow();
        return highest.compareTo(lowest.multiply(MAX_PRICE_RATIO)) > 0;
    }

    private static Set<String> markedBrandsIn(List<String> listingNames) {
        return listingNames.stream()
                .flatMap(listingName -> BRAND.matcher(listingName).results())
                .map((MatchResult brand) -> brand.group(1))
                .collect(Collectors.toSet());
    }
}
