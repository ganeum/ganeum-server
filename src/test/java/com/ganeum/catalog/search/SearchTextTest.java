package com.ganeum.catalog.search;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class SearchTextTest {

    @ParameterizedTest
    @CsvSource(
            delimiter = '|',
            value = {
                "서울 우유|서울우유",
                "신라면(5개입)|신라면5개입",
                "Coca-Cola!|cocacola",
                "'  계란/달걀  '|계란달걀",
                "(!)|''",
            })
    void normalizeKeepsOnlyLowercaseLettersAndDigits(String text, String expectedText) {
        // when
        String normalizedText = SearchText.normalize(text);

        // then
        assertThat(normalizedText).isEqualTo(expectedText);
    }
}
