package com.ganeum.source.online;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("판매글 앞의 브랜드 표시 읽기")
class KnownBrandsTest {

    @Test
    @DisplayName("【】에 적힌 이름이 아는 브랜드일 때만 고르고, 판매자 이름이나 모르는 회사는 고르지 않는다")
    void findsOnlyKnownBrand() {
        // when, then
        assertThat(KnownBrands.findMarkedIn("【자연퐁】 솔잎 490ml")).contains("자연퐁");
        assertThat(KnownBrands.findMarkedIn("【셀러허브】【해표】 카놀라유 900ml")).contains("해표");
        assertThat(KnownBrands.findMarkedIn("【리치스】 황도 슬라이스 400g")).isEmpty();
        assertThat(KnownBrands.findMarkedIn("자연퐁 솔잎 490ml")).isEmpty();
    }
}
