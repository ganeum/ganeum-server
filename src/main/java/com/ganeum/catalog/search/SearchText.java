package com.ganeum.catalog.search;

import java.util.Locale;
import java.util.regex.Pattern;

final class SearchText {

    private static final Pattern NOT_LETTER_OR_DIGIT = Pattern.compile("[^\\p{L}\\p{N}]");

    private SearchText() {}

    static String normalize(String text) {
        return NOT_LETTER_OR_DIGIT.matcher(text).replaceAll("").toLowerCase(Locale.ROOT);
    }
}
