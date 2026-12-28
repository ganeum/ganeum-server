package com.ganeum.account.dto;

import jakarta.validation.constraints.Pattern;

/** 요청으로 받는 비교 기본값. 보내지 않은 칸은 null이고, 그 칸은 바꾸지 않는다. */
public record CompareDefaults(
        // 행정표준코드의 시도 코드다. 2026-07-01에 광주(29)와 전남(46)이 없어지고 전남광주통합특별시(12)가 생겼다.
        @Pattern(regexp = "NATIONAL|11|12|26|27|28|30|31|36|41|43|44|47|48|50|51|52", message = "선택할 수 없는 지역이에요.")
        String region,

        @Pattern(regexp = "OFFLINE|ONLINE|ALL", message = "선택할 수 없는 판매 채널이에요.")
        String channel,

        @Pattern(regexp = "1M|3M|6M|1Y", message = "선택할 수 없는 비교 기간이에요.")
        String period) {}
