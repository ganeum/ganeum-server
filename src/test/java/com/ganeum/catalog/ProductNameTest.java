package com.ganeum.catalog;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class ProductNameTest {

    @ParameterizedTest
    @CsvSource({
        "농심 신라면(120g*5입) 기획, 농심신라면, 120g×5개, 5",
        "칠성사이다(1.8L), 칠성사이다, 1800ml, 1",
        "물티슈(캡형)(100매*10팩), 물티슈캡형, 100개×10개, 10",
        "호정가 조청유과 200g, 호정가조청유과, 200g, 1",
        "농심 육개장 사발면, 농심육개장사발면, '', 1"
    })
    @DisplayName("이름에서 비교용 이름, 규격, 묶음 개수를 나눈다")
    void splitsName(String name, String cleanName, String specLabel, int packCount) {
        // when, then
        assertThat(ProductName.of(name))
                .extracting(ProductName::cleanName, ProductName::specLabel, ProductName::packCount)
                .containsExactly(cleanName, specLabel, packCount);
    }

    @Test
    @DisplayName("이관한 참가격 상품 529개의 비교용 이름, 규격, 묶음 개수와 모두 같다")
    void matchesMigratedProducts() throws IOException {
        // given
        List<String[]> products = migratedChamgagyeokProducts();

        // when, then
        assertThat(products)
                .hasSize(529)
                .allSatisfy(product -> assertThat(ProductName.of(product[4]))
                        .extracting(ProductName::cleanName, ProductName::specLabel, ProductName::packCount)
                        .containsExactly(product[5], product[6], Integer.parseInt(product[9])));
    }

    private static List<String[]> migratedChamgagyeokProducts() throws IOException {
        try (BufferedReader reader = new BufferedReader(new InputStreamReader(
                ProductNameTest.class.getResourceAsStream("/catalog-8e47df3/product.tsv"), StandardCharsets.UTF_8))) {
            return reader.lines()
                    .map(line -> line.split("\t"))
                    .filter(columns -> columns[3].startsWith("참가격"))
                    .toList();
        }
    }
}
