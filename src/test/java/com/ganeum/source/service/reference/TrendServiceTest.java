package com.ganeum.source.service.reference;

import static com.ganeum.global.jooq.Tables.ITEM;
import static com.ganeum.global.jooq.Tables.ITEM_REFERENCE;
import static com.ganeum.global.jooq.Tables.ITEM_SOURCE_CODE;
import static com.ganeum.global.jooq.Tables.ITEM_TREND_POINT;
import static com.ganeum.global.jooq.Tables.KOSIS_INDEX;
import static com.ganeum.source.SourcePriceFixture.link;
import static com.ganeum.source.SourcePriceFixture.saveKamisPrice;
import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.catalog.CatalogFixture;
import com.ganeum.catalog.ProductSource;
import com.ganeum.catalog.dto.ItemUpdateRequest;
import com.ganeum.catalog.entity.TrendSource;
import com.ganeum.catalog.service.CatalogEditService;
import com.ganeum.source.SourcePriceFixture.KamisVariety;
import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.service.FetchParams;
import com.ganeum.source.service.PricesCollected;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.context.ApplicationEventPublisher;

@DisplayName("품목 추이 계산")
class TrendServiceTest extends IntegrationTestSupport {

    static final LocalDate SURVEY_DATE = LocalDate.of(2026, 11, 17);
    static final long MILK = 141L;
    static final long EGG = 50L;
    static final long EGG_PRODUCT = 584L;
    static final long RAMEN = 115L;
    static final KamisVariety MILK_CARTON = new KamisVariety("500-9908-23", "흰우유", "-", 1, "L");
    static final KamisVariety GRADED_EGG = new KamisVariety("500-9903-21", "XL10구", "등급란", 10, "구");

    @Autowired
    ApplicationEventPublisher eventPublisher;

    @Autowired
    CatalogEditService catalogEditService;

    @BeforeEach
    void setUpCatalog() {
        CatalogFixture.load(dslContext);
        linkItem(MILK, "KAMIS", "500-9908-23");
        linkItem(RAMEN, "KOSIS", "B01A01109");
    }

    @Test
    @DisplayName("KAMIS 추이는 비교 단위당 전국 가격이고, 참가격으로 판정하는 우유도 추이는 생기지만 품목 기준가는 생기지 않는다")
    void kamisTrend() {
        // given: 우유의 비교 단위는 100ml이다
        saveKamisPrice(dslContext, SURVEY_DATE.minusDays(40), MILK_CARTON, "1101", "A", 2800);
        saveKamisPrice(dslContext, SURVEY_DATE, MILK_CARTON, "1101", "A", 2900);
        saveKamisPrice(dslContext, SURVEY_DATE, MILK_CARTON, "2601", "B", 3100);

        // when: 처음 계산할 때는 받은 날짜보다 앞선 원본까지 계산한다
        publishCollected(FetchSource.KAMIS_RETAIL);

        // then
        assertThat(describeTrend(MILK)).containsExactly("KAMIS 2026-10-08 280.00", "KAMIS 2026-11-17 300.00");
        assertThat(dslContext.fetchCount(ITEM_REFERENCE)).isZero();
    }

    @Test
    @DisplayName("상품이 있는 KAMIS 품목은 방금 계산한 상품 기준가로 추이를 만든다")
    void kamisProductTrend() {
        // given: 계란의 비교 단위는 30구다
        dslContext
                .update(ITEM)
                .set(ITEM.KAMIS_PRODUCT_RULE, "VARIETY_GRADE")
                .where(ITEM.ID.eq(EGG))
                .execute();
        link(dslContext, EGG_PRODUCT, ProductSource.KAMIS, "500-9903-21", "등급란");
        saveKamisPrice(dslContext, SURVEY_DATE, GRADED_EGG, "1000", "", 3650);

        // when
        publishCollected(FetchSource.KAMIS_RETAIL);

        // then
        assertThat(describeTrend(EGG)).containsExactly("KAMIS 2026-11-17 10950.00");
    }

    @Test
    @DisplayName("KOSIS 추이는 지금 쓰는 통계표의 지수만 쓴다")
    void kosisTrend() {
        // given
        saveIndex("DT_1M25112", LocalDate.of(2026, 10, 1), "101.5");
        saveIndex("DT_1M25112", LocalDate.of(2026, 11, 1), "102.25");
        saveIndex("DT_1J22112", LocalDate.of(2026, 11, 1), "118.3");

        // when
        publishCollected(FetchSource.KOSIS_INDEX);
        publishCollected(FetchSource.KOSIS_INDEX);

        // then
        assertThat(describeTrend(RAMEN)).containsExactly("KOSIS 2026-10-01 101.50", "KOSIS 2026-11-01 102.25");
    }

    @Test
    @DisplayName("관리자가 추이 출처를 없애면 있던 추이도 바로 없어진다")
    void removesTrendWhenSourceIsNone() {
        // given
        saveIndex("DT_1M25112", LocalDate.of(2026, 11, 1), "102.25");
        publishCollected(FetchSource.KOSIS_INDEX);

        // when
        catalogEditService.updateItem(ADMIN_ID, RAMEN, new ItemUpdateRequest(null, null, null, TrendSource.NONE, null));

        // then
        assertThat(describeTrend(RAMEN)).isEmpty();
    }

    @Test
    @DisplayName("한 번도 계산하지 않았을 때 한 품목이 바뀌면 모든 품목의 지난 추이를 계산한다")
    void changedItemBeforeFirstCalculation() {
        // given
        saveKamisPrice(dslContext, SURVEY_DATE.minusDays(40), MILK_CARTON, "1101", "A", 2800);
        saveIndex("DT_1M25112", LocalDate.of(2026, 11, 1), "102.25");

        // when: 라면의 추이 출처만 바꾼다
        catalogEditService.updateItem(
                ADMIN_ID, RAMEN, new ItemUpdateRequest(null, null, null, TrendSource.KOSIS, null));

        // then
        assertThat(describeTrend(RAMEN)).containsExactly("KOSIS 2026-11-01 102.25");
        assertThat(describeTrend(MILK)).containsExactly("KAMIS 2026-10-08 280.00");
    }

    @Test
    @DisplayName("KOSIS 지수를 받은 지 오래됐어도 KAMIS 가격을 받을 때 KOSIS 추이를 함께 만든다")
    void kosisTrendAfterKamisCollection() {
        // given
        saveIndex("DT_1M25112", LocalDate.of(2026, 11, 1), "102.25");

        // when
        publishCollected(FetchSource.KAMIS_RETAIL);

        // then
        assertThat(describeTrend(RAMEN)).containsExactly("KOSIS 2026-11-01 102.25");
    }

    private void publishCollected(FetchSource source) {
        eventPublisher.publishEvent(new PricesCollected(source, 1L, FetchParams.ofDates(SURVEY_DATE, SURVEY_DATE)));
    }

    private void linkItem(long itemId, String source, String code) {
        dslContext
                .insertInto(ITEM_SOURCE_CODE)
                .set(ITEM_SOURCE_CODE.ITEM_ID, itemId)
                .set(ITEM_SOURCE_CODE.SOURCE, source)
                .set(ITEM_SOURCE_CODE.CODE, code)
                .execute();
    }

    private void saveIndex(String tableId, LocalDate month, String value) {
        dslContext
                .insertInto(KOSIS_INDEX)
                .set(KOSIS_INDEX.SOURCE_FETCH_ID, 1L)
                .set(KOSIS_INDEX.TABLE_ID, tableId)
                .set(KOSIS_INDEX.ITEM_CODE, "B01A01109")
                .set(KOSIS_INDEX.ITEM_NAME, "라면")
                .set(KOSIS_INDEX.REGION_CODE, "T10")
                .set(KOSIS_INDEX.MONTH, month)
                .set(KOSIS_INDEX.VALUE, new BigDecimal(value))
                .execute();
    }

    private List<String> describeTrend(long itemId) {
        return dslContext
                .selectFrom(ITEM_TREND_POINT)
                .where(ITEM_TREND_POINT.ITEM_ID.eq(itemId))
                .orderBy(ITEM_TREND_POINT.POINT_DATE)
                .fetch(point -> "%s %s %s".formatted(point.getSource(), point.getPointDate(), point.getValue()));
    }
}
