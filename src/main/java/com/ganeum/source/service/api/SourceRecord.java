package com.ganeum.source.service.api;

import com.ganeum.source.service.SourceException;
import java.util.Map;

public record SourceRecord(Map<String, String> values) {

    public String required(String name) {
        String value = optional(name);
        if (value == null) {
            throw new SourceException("응답 형식이 바뀌었어요: " + name + " 값이 없어요");
        }
        return value;
    }

    public long requiredLong(String name) {
        String value = required(name);
        try {
            return Long.parseLong(value);
        } catch (NumberFormatException exception) {
            throw new SourceException("응답 형식이 바뀌었어요: " + name + " 값이 숫자가 아니에요", exception);
        }
    }

    public String optional(String name) {
        String value = values.get(name);
        if (value == null || value.isBlank()) {
            return null;
        }
        return value;
    }
}
