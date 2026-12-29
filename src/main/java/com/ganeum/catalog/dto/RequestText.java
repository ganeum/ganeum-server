package com.ganeum.catalog.dto;

final class RequestText {

    private RequestText() {}

    static String strip(String text) {
        if (text == null) {
            return null;
        }
        return text.strip();
    }
}
