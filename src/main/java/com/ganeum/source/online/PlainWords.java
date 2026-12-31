package com.ganeum.source.online;

import java.util.Comparator;
import java.util.List;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

final class PlainWords {

    private static final Pattern ONLY_PLAIN_WORDS = Pattern.compile(WordFile.read("/online-plain-words.txt").stream()
            .flatMap(List::stream)
            .sorted(Comparator.comparingInt(String::length).reversed())
            .map(Pattern::quote)
            .collect(Collectors.joining("|", "(?:\\s|", ")*")));

    private PlainWords() {}

    static boolean isAllOf(String text) {
        return ONLY_PLAIN_WORDS.matcher(text).matches();
    }
}
