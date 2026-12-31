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

    static final SizedProduct RAMEN_FIVE_PACK = ramen("115", 5);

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
        boolean same = listing(listingName, "120", 1).isNameOf(productName);

        // then
        assertThat(same).isEqualTo(expected);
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
        SizedProduct largeSingle = ramen("575", 1);

        // when
        ListingName name =
                SizedProduct.splitWholePack(listing("맛있는라면", "575", 1), List.of(RAMEN_FIVE_PACK, largeSingle));

        // then
        assertThat(name.packCount()).isOne();
    }

    private static SizedProduct ramen(String pieceAmount, int packCount) {
        return new SizedProduct(77L, 115L, "맛있는라면", new BigDecimal(pieceAmount), AmountUnit.G, packCount);
    }

    private static ListingName listing(String cleanName, String amount, int packCount) {
        return new ListingName(cleanName, cleanName, new BigDecimal(amount), AmountUnit.G, packCount);
    }
}
