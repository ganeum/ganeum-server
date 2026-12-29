package com.ganeum.source.online;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public enum WaitingReason {
    FEW_LISTINGS("판매글이 적어요."),
    KAMIS_ITEM("KAMIS 가격으로 판정하는 품목이라 어느 부위나 등급인지 확인해야 해요."),
    OTHER_UNIT("품목을 비교하는 단위와 용량의 단위가 달라요."),
    NO_ITEM_NAME("이름에 품목 이름이 없어서 다른 품목일 수 있어요."),
    OTHER_ITEM("다른 품목을 뜻하는 낱말이 있어요."),
    GENERIC_NAME("이름만으로는 어느 브랜드인지 알 수 없어요."),
    MANY_BRANDS("브랜드가 다른 판매글이 섞여 있어요."),
    MIXED_PRICE("한 개 값이 세 배 넘게 차이 나서 묶음 수를 잘못 읽었을 수 있어요."),
    REPEATED_LISTING("한 판매자가 번호만 바꿔 올린 글뿐이라 상품 이름을 믿기 어려워요."),
    REOPENED("관리자가 연결을 취소했어요.");

    /** 온라인 판정에 필요한 판매글 수와 같다. */
    public static final int MIN_LISTINGS = 5;

    private static final int MIN_NAME_LENGTH_BESIDE_ITEM = 2;
    // 실제 묶음의 95%는 한 개 값의 차이가 세 배보다 작다.
    private static final BigDecimal MAX_PRICE_RATIO = BigDecimal.valueOf(3);
    private static final Pattern BRAND = Pattern.compile("【([^】]*)】");

    private final String description;

    public static Optional<WaitingReason> of(ItemCandidate item, ListingName name, List<GroupedListing> listings) {
        if (listings.size() < MIN_LISTINGS) {
            return Optional.of(FEW_LISTINGS);
        }
        if (item.judgedByKamis()) {
            return Optional.of(KAMIS_ITEM);
        }
        if (!item.isComparableIn(name.unit())) {
            return Optional.of(OTHER_UNIT);
        }
        if (!item.isNamedIn(name.cleanName())) {
            return Optional.of(NO_ITEM_NAME);
        }
        if (item.looksLikeOtherItem(name.cleanName())) {
            return Optional.of(OTHER_ITEM);
        }
        int lengthBesideItem =
                name.cleanName().length() - item.keywordIn(name.cleanName()).length();
        if (lengthBesideItem < MIN_NAME_LENGTH_BESIDE_ITEM) {
            return Optional.of(GENERIC_NAME);
        }
        List<String> listingNames = listings.stream().map(GroupedListing::name).toList();
        if (brandsIn(listingNames).size() > 1) {
            return Optional.of(MANY_BRANDS);
        }
        if (hasMixedPrices(listings)) {
            return Optional.of(MIXED_PRICE);
        }
        long distinctNameCount = listingNames.stream()
                .map(ListingNameReader::withoutSellerMarks)
                .map(ListingNameReader::clean)
                .distinct()
                .count();
        if (distinctNameCount == 1) {
            return Optional.of(REPEATED_LISTING);
        }
        return Optional.empty();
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

    private static Set<String> brandsIn(List<String> listingNames) {
        return listingNames.stream()
                .flatMap(listingName -> BRAND.matcher(listingName).results())
                .map((MatchResult brand) -> brand.group(1))
                .collect(Collectors.toSet());
    }
}
