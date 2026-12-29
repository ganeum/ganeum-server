package com.ganeum.source.service.kamis;

import java.util.Map;
import java.util.Objects;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

final class KamisProductName {

    static final String NO_GRADE = "-";

    private static final Pattern VARIETY = Pattern.compile("([^()]*)(?:\\(([^()]*)\\))?");
    private static final Map<String, String> SIZES = Map.of("大", "대", "中", "중", "小", "소");
    private static final Pattern STORAGE = Pattern.compile("냉동|냉장");
    // 수산물은 국산이 대부분이라 수입산일 때만 적는다.
    private static final String DOMESTIC = "국산";

    private KamisProductName() {}

    static String of(String itemName, String varietyName, String gradeName) {
        Matcher variety = VARIETY.matcher(varietyName);
        if (!variety.matches()) {
            return joinWords(itemName, varietyName, gradeName);
        }
        String base = variety.group(1).strip();
        String storage = storageOf(varietyName);
        String size = SIZES.get(gradeName);
        if (storage == null && size == null) {
            return joinWords(itemName, varietyName, gradeName);
        }
        String noun = itemName;
        String place = STORAGE.matcher(base).replaceAll("");
        if (place.contains(itemName)) {
            noun = place;
            place = "";
        } else if (place.equals(DOMESTIC)) {
            place = "";
        }
        String notes = Stream.of(place, Objects.requireNonNullElse(size, ""))
                .filter(note -> !note.isEmpty())
                .collect(Collectors.joining("·"));
        if (!notes.isEmpty()) {
            notes = "(" + notes + ")";
        }
        return joinWords(storage, noun, notes);
    }

    private static String storageOf(String varietyName) {
        if (varietyName.contains("냉동")) {
            return "냉동";
        }
        if (varietyName.contains("냉장")) {
            return "생물";
        }
        if (varietyName.contains("염장")) {
            return "염장";
        }
        return null;
    }

    private static String joinWords(String... words) {
        return Stream.of(words)
                .filter(word -> word != null && !word.isEmpty() && !word.equals(NO_GRADE))
                .distinct()
                .collect(Collectors.joining(" "));
    }
}
