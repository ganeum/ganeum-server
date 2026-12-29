package com.ganeum.source.service;

import com.fasterxml.jackson.annotation.JsonInclude;
import java.time.LocalDate;

/** 필드 이름을 바꾸면 source_fetch.params에 JSON으로 남은 지난 조건을 읽지 못한다. */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record FetchParams(LocalDate from, LocalDate to, String file) {

    public static FetchParams none() {
        return new FetchParams(null, null, null);
    }

    public static FetchParams ofDates(LocalDate from, LocalDate to) {
        return new FetchParams(from, to, null);
    }

    public static FetchParams ofFile(String fileName) {
        return new FetchParams(null, null, fileName);
    }
}
