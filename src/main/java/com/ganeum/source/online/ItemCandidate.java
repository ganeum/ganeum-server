package com.ganeum.source.online;

import com.ganeum.catalog.AmountUnit;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public record ItemCandidate(
        long id,
        Set<String> keywords,
        Set<String> decisiveKeywords,
        Set<String> otherItemWords,
        AmountUnit comparedUnit,
        boolean judgedByKamis) {

    private static final Pattern SEPARATOR = Pattern.compile("[·,.()/]");

    // 별칭으로 두면 앱 검색 결과까지 바뀐다.
    private static final Map<String, Set<String>> DECISIVE_KEYWORDS = Map.of("컵라면", Set.of("컵", "사발", "범벅", "왕뚜껑"));

    private static final Map<String, Set<String>> OTHER_ITEM_WORDS = Map.of(
            "포기김치", Set.of("총각", "나박", "백김치", "열무", "파김치", "겉절이", "깍두기"),
            "냉동만두", Set.of("만두피"),
            "라면", Set.of("스프"),
            "수프", Set.of("건더기"),
            "설탕", Set.of("에리스리톨", "스테비아"),
            "샴푸", Set.of("린스"),
            "콜라", Set.of("환타", "스프라이트"));

    public static ItemCandidate of(
            long id,
            String sourceName,
            String displayName,
            List<String> aliases,
            String compareUnit,
            boolean judgedByKamis) {
        Set<String> decisiveKeywords = DECISIVE_KEYWORDS.getOrDefault(displayName, Set.of());
        Set<String> keywords = Stream.of(
                        Stream.of(sourceName, displayName), aliases.stream(), decisiveKeywords.stream())
                .flatMap(names -> names)
                .flatMap(SEPARATOR::splitAsStream)
                .map(ListingNameReader::clean)
                .filter(keyword -> !keyword.isEmpty())
                .collect(Collectors.toUnmodifiableSet());
        return new ItemCandidate(
                id,
                keywords,
                decisiveKeywords,
                OTHER_ITEM_WORDS.getOrDefault(displayName, Set.of()),
                comparedUnitOf(compareUnit),
                judgedByKamis);
    }

    public static Optional<ItemCandidate> choose(List<ItemCandidate> candidates, String cleanName, AmountUnit unit) {
        List<ItemCandidate> decided = candidates.stream()
                .filter(item -> item.decisiveKeywords().stream().anyMatch(cleanName::contains))
                .toList();
        if (decided.size() == 1) {
            return Optional.of(decided.getFirst());
        }
        List<ItemCandidate> named =
                candidates.stream().filter(item -> item.isNamedIn(cleanName)).toList();
        if (named.isEmpty()) {
            return onlyOne(candidates.stream()
                    .filter(item -> item.isComparableIn(unit))
                    .toList());
        }
        ItemCandidate mostSpecific = named.stream()
                .max(Comparator.comparingInt(item -> item.keywordIn(cleanName).length()))
                .orElseThrow();
        List<ItemCandidate> unrelated = named.stream()
                .filter(item -> !mostSpecific.keywordIn(cleanName).contains(item.keywordIn(cleanName)))
                .toList();
        List<ItemCandidate> equallySpecific = named.stream()
                .filter(item -> item.keywordIn(cleanName).equals(mostSpecific.keywordIn(cleanName)))
                .toList();
        if (!unrelated.isEmpty()) {
            return Optional.empty();
        }
        if (equallySpecific.size() == 1) {
            return Optional.of(mostSpecific);
        }
        return onlyOne(equallySpecific.stream()
                .filter(item -> item.isComparableIn(unit))
                .toList());
    }

    public boolean isNamedIn(String cleanName) {
        return !keywordIn(cleanName).isEmpty();
    }

    boolean looksLikeOtherItem(String cleanName) {
        return otherItemWords.stream().anyMatch(cleanName::contains);
    }

    String keywordIn(String cleanName) {
        return keywords.stream()
                .filter(cleanName::contains)
                .max(Comparator.comparingInt(String::length).thenComparing(Comparator.naturalOrder()))
                .orElse("");
    }

    boolean isComparableIn(AmountUnit unit) {
        return comparedUnit == null || comparedUnit == unit;
    }

    private static Optional<ItemCandidate> onlyOne(List<ItemCandidate> candidates) {
        if (candidates.size() == 1) {
            return Optional.of(candidates.getFirst());
        }
        return Optional.empty();
    }

    private static AmountUnit comparedUnitOf(String compareUnit) {
        return switch (compareUnit) {
            case "G", "KG" -> AmountUnit.G;
            case "ML", "L" -> AmountUnit.ML;
            case "M" -> AmountUnit.M;
            default -> null;
        };
    }
}
