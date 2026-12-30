package com.ganeum.global.region;

import java.util.Arrays;
import java.util.Optional;
import lombok.Getter;
import lombok.RequiredArgsConstructor;

// 광주(29)와 전남(46)은 2026-07-01에 12로 합쳐졌다.
@Getter
@RequiredArgsConstructor
public enum Region {
    NATIONAL("NATIONAL", "전국 평균"),
    SEOUL("11", "서울"),
    JEONNAM_GWANGJU("12", "전남광주"),
    BUSAN("26", "부산"),
    DAEGU("27", "대구"),
    INCHEON("28", "인천"),
    DAEJEON("30", "대전"),
    ULSAN("31", "울산"),
    SEJONG("36", "세종"),
    GYEONGGI("41", "경기"),
    CHUNGBUK("43", "충북"),
    CHUNGNAM("44", "충남"),
    GYEONGBUK("47", "경북"),
    GYEONGNAM("48", "경남"),
    JEJU("50", "제주"),
    GANGWON("51", "강원"),
    JEONBUK("52", "전북");

    private final String code;
    private final String displayName;

    public static Optional<Region> ofCode(String code) {
        return Arrays.stream(values())
                .filter(region -> region.code.equals(code))
                .findFirst();
    }
}
