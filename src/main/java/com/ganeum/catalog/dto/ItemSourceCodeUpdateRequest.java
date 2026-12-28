package com.ganeum.catalog.dto;

import jakarta.validation.constraints.Size;

/** 보내지 않은 칸은 바꾸지 않는다. note와 excludedVarieties는 빈 문자열을 보내면 지운다. */
public record ItemSourceCodeUpdateRequest(
        @Size(min = 1, max = 30) String code,
        @Size(max = 100) String note,
        @Size(max = 100) String excludedVarieties) {

    public ItemSourceCodeUpdateRequest {
        code = RequestText.strip(code);
        note = RequestText.strip(note);
        excludedVarieties = RequestText.strip(excludedVarieties);
    }
}
