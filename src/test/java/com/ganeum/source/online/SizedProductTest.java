package com.ganeum.source.online;

import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.catalog.AmountUnit;
import java.math.BigDecimal;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

@DisplayName("판매글과 같은 상품 찾기")
class SizedProductTest {

    static final SizedProduct RAMEN_FIVE_PACK = ramen("맛있는라면", "115", 5);

    @ParameterizedTest
    @CsvSource({
        "열라면, 열라면, true",
        "오뚜기열라면, 열라면, true",
        "cj백설흑설탕, 백설흑설탕, true",
        "삼양삼양라면, 삼양라면, true",
        "샘표진간장금f3, 진간장금f3, true",
        "농심열라면, 열라면, false",
        "오뚜기마열라면, 열라면, false",
        "하얀설탕, 큐원하얀설탕, false",
        "라면, 삼양라면, false"
    })
    @DisplayName("이름이 같거나 그 상품의 제조사만 앞에 더 붙었으면 같은 상품으로 본다")
    void comparesNamesWithoutMaker(String listingName, String productName, boolean expected) {
        // when
        boolean same = ramen(productName, "120", 1).isNamedIn(listing(listingName, "120", 1));

        // then
        assertThat(same).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({
        "도브바디워시뷰티너리싱, 도브 뷰티 너리싱 바디워시(1L), true",
        "오뚜기참깨라면큰컵컵라면야식, 오뚜기 참깨라면 컵(110g), true",
        "cj제일제당백미햇반최신생산제품, 햇반(210g), true",
        "백설고소함가득참기름캔, 백설 고소함가득 참기름 (500ML), true",
        "매일유업매일소화가잘되는우유, 매일 소화가 잘되는 우유(930ml), true",
        "오뚜기오뚜기밥즉석밥, 오뚜기밥(210g), true",
        "큐원중력분밀가루, 큐원 중력 밀가루(1kg), true",
        "해표우리밀밀가루강력분, 해표 우리밀 밀가루(750g), false",
        "매일유업임페리얼드림xo3단계, 임페리얼 드림 XO 3단계(800g), false",
        "큰컵라면오뚜기참깨라면볶음면, 오뚜기 참깨라면 컵(110g), false",
        "cj제일제당햇반흑미밥, 햇반(210g), false",
        "오뚜기진라면매운맛및열라면, 열라면(5개입), false",
        "해표우리밀통밀가루, 해표 우리밀 밀가루(750g), false",
        "피죤핑크로즈섬유유연제리필, 피죤 섬유유연제 핑크로즈(2.1L), false",
        "농심오뚜기옛날국수소면, 옛날국수 소면(900g), false",
        "도브바디워시뷰티, 도브 뷰티 너리싱 바디워시(1L), false"
    })
    @DisplayName("상품 이름의 낱말이 순서와 상관없이 모두 있고 남은 말이 뜻을 바꾸지 않으면 같은 상품이고, 모르는 말이 남으면 다른 상품이다")
    void allowsOnlyPlainExtraWords(String listingName, String productName, boolean expected) {
        // when
        boolean same = ramen(productName, "120", 1).isNamedIn(listing(listingName, "120", 1));

        // then
        assertThat(same).isEqualTo(expected);
    }

    @ParameterizedTest
    @CsvSource({"97, 동원", "98, ''"})
    @DisplayName("【】의 브랜드를 이름에 넣되, 저장할 수 있는 100자를 넘으면 넣지 않는다")
    void addsMarkedBrandWithinNameLimit(int nameLength, String expectedBrand) {
        // given
        SizedProduct product = ramen("동원 황도 슬라이스(400g)", "400", 1);
        String displayName = "황도 슬라이스".concat(" ".repeat(nameLength - 7));
        ListingName name = new ListingName("황도슬라이스", displayName, new BigDecimal("400"), AmountUnit.G, 1);

        // when
        ListingName brandedName = SizedProduct.addMarkedBrand(name, "【동원】 황도 슬라이스 400g", List.of(product));

        // then
        assertThat(brandedName.cleanName()).isEqualTo(expectedBrand + "황도슬라이스");
        assertThat(brandedName.displayName()).hasSizeLessThanOrEqualTo(100);
    }

    @Test
    @DisplayName("한 상품의 이름이 다른 상품의 이름에 들어 있으면 더 자세한 이름의 상품만 고르고, 묶음 수만 다른 상품은 모두 고른다")
    void choosesMostSpecificProduct() {
        // given
        SizedProduct ramen = ramen("오뚜기 참깨라면(110g)", "110", 1);
        SizedProduct cup = ramen("오뚜기 참깨라면 컵(110g)", "110", 1);
        SizedProduct cupSixPack = ramen("오뚜기 참깨라면 컵(6개입)", "110", 6);

        // when
        List<SizedProduct> products = SizedProduct.findMostSpecific(List.of(ramen, cup, cupSixPack));

        // then
        assertThat(products).containsExactly(cup, cupSixPack);
    }

    @ParameterizedTest
    @CsvSource({"575, 1, 115, 5", "575, 4, 115, 20", "115, 5, 115, 5", "300, 1, 300, 1", "575, 5, 575, 5"})
    @DisplayName("묶음 전체의 무게는 한 개 무게와 개수로 나누고, 개수까지 적혀 있어 전체인지 알 수 없으면 그대로 둔다")
    void splitsWholePack(String amount, int packCount, String pieceAmount, int pieceCount) {
        // when
        ListingName split = SizedProduct.splitWholePack(listing("맛있는라면", amount, packCount), List.of(RAMEN_FIVE_PACK));

        // then
        assertThat(split.amount()).isEqualByComparingTo(pieceAmount);
        assertThat(split.packCount()).isEqualTo(pieceCount);
    }

    @Test
    @DisplayName("한 개 용량이 판매글과 같은 상품이 따로 있으면 나누지 않는다")
    void keepsAmountOfSinglePiece() {
        // given
        SizedProduct largeSingle = ramen("맛있는라면", "575", 1);

        // when
        ListingName name =
                SizedProduct.splitWholePack(listing("맛있는라면", "575", 1), List.of(RAMEN_FIVE_PACK, largeSingle));

        // then
        assertThat(name.packCount()).isOne();
    }

    private static SizedProduct ramen(String name, String pieceAmount, int packCount) {
        return SizedProduct.of(77L, 115L, name, new BigDecimal(pieceAmount), AmountUnit.G, packCount);
    }

    private static ListingName listing(String cleanName, String amount, int packCount) {
        return new ListingName(cleanName, cleanName, new BigDecimal(amount), AmountUnit.G, packCount);
    }
}
