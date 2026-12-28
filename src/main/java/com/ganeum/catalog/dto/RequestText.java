package com.ganeum.catalog.dto;

/** 관리자가 붙여 넣은 이름의 앞뒤 공백을 지운다. 남겨 두면 같은 이름이 다른 값으로 저장된다. */
final class RequestText {

    private RequestText() {}

    static String strip(String text) {
        if (text == null) {
            return null;
        }
        return text.strip();
    }
}
