package com.ganeum.source.service.kamis;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class KamisProductNameTest {

    @ParameterizedTest
    @CsvSource({
        "한우, 등심, 1++등급, 한우 등심 1++등급",
        "돼지고기, 삼겹살, 삼겹살, 돼지고기 삼겹살",
        "수입 소고기, 갈비살, 호주산, 수입 소고기 갈비살 호주산",
        "고등어, 국산(신선 냉장), 中, 생물 고등어 (중)",
        "갈치, 국산(냉동), 大, 냉동 갈치 (대)",
        "갈치, 국산(냉장), 小, 생물 갈치 (소)",
        "조기, 참조기(냉동), 中, 냉동 참조기 (중)",
        "명태, 냉동(원양수입통합), 大, 냉동 명태 (대)",
        "오징어, 원양(냉동), 小, 냉동 오징어 (원양·소)",
        "꽃게, 냉동, -, 냉동 꽃게",
        "꽃게, 수꽃게(냉장), -, 생물 수꽃게"
    })
    @DisplayName("이관할 때 사람이 다듬은 이름과 같은 이름을 만든다")
    void matchesMigratedNames(String itemName, String varietyName, String gradeName, String productName) {
        assertThat(KamisProductName.of(itemName, varietyName, gradeName)).isEqualTo(productName);
    }

    @ParameterizedTest
    @CsvSource({
        "오징어, 연근해(신선 냉장), 大, 생물 오징어 (연근해·대)",
        "꽃게, 암꽃게(냉동), -, 냉동 암꽃게",
        "꽃게, 암꽃게(냉장), -, 생물 암꽃게",
        "명태, 냉동가공, 大, 냉동 명태 (가공·대)",
        "고등어, 수입산(염장), 大, 염장 고등어 (수입산·대)"
    })
    @DisplayName("이관한 뒤에 조사하기 시작한 품종도 같은 방식으로 이름을 짓는다")
    void namesNewVarieties(String itemName, String varietyName, String gradeName, String productName) {
        assertThat(KamisProductName.of(itemName, varietyName, gradeName)).isEqualTo(productName);
    }
}
