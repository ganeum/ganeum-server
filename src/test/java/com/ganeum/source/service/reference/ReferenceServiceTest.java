package com.ganeum.source.service.reference;

import static com.ganeum.catalog.ReferenceFixture.saveStoreReference;
import static com.ganeum.global.jooq.Tables.ITEM_JUDGE_BAND;
import static com.ganeum.global.jooq.Tables.ITEM_REFERENCE;
import static com.ganeum.global.jooq.Tables.ITEM_SOURCE_CODE;
import static com.ganeum.global.jooq.Tables.KAMIS_PRICE;
import static com.ganeum.global.jooq.Tables.ONLINE_PRICE;
import static com.ganeum.global.jooq.Tables.PRODUCT_REFERENCE;
import static com.ganeum.global.jooq.Tables.PRODUCT_SOURCE_CODE;
import static com.ganeum.source.SourcePriceFixture.link;
import static com.ganeum.source.SourcePriceFixture.saveKamisPrice;
import static com.ganeum.source.SourcePriceFixture.saveListing;
import static com.ganeum.source.SourcePriceFixture.saveListingPrice;
import static com.ganeum.source.SourcePriceFixture.saveStorePrice;
import static com.ganeum.source.SourcePriceFixture.saveStorePrices;
import static com.ganeum.source.SourcePriceFixture.saveStores;
import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.catalog.CatalogFixture;
import com.ganeum.catalog.ProductSource;
import com.ganeum.global.jooq.tables.records.ProductReferenceRecord;
import com.ganeum.source.SourcePriceFixture.KamisVariety;
import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.service.FetchParams;
import com.ganeum.source.service.PricesCollected;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@DisplayName("상품 기준가 계산")
class ReferenceServiceTest extends IntegrationTestSupport {

    static final LocalDate SURVEY_DATE = LocalDate.of(2026, 11, 6);
    static final LocalDate LAST_PRICE_DATE = LocalDate.of(2026, 11, 7);
    static final long FRIED_RICE_ITEM = 127L;
    static final long CHEESE_ITEM = 151L;
    static final long ZUCCHINI_ITEM = 11L;
    static final long RAMEN_ITEM = 115L;
    static final long FRIED_RICE = 133L;
    static final long CHEESE = 247L;
    static final long OTHER_CHEESE = 248L;
    static final long FIVE_PACK_RAMEN = 79L;
    static final long EGG = 584L;
    static final long FRIED_RICE_GOOD_ID = 1300L;
    static final long CHEESE_GOOD_ID = 2400L;
    static final long OTHER_CHEESE_GOOD_ID = 2401L;
    static final long RAMEN_GROUP_ID = 7L;
    static final long FIRST_STORE = 100L;

    @Autowired
    ReferenceService referenceService;

    LocalDate today;

    @BeforeEach
    void setUpCatalog() {
        today = LocalDate.now(ZoneId.of("Asia/Seoul"));
        CatalogFixture.load(dslContext);
        link(dslContext, FRIED_RICE, ProductSource.CHAMGAGYEOK, String.valueOf(FRIED_RICE_GOOD_ID), "");
        link(dslContext, CHEESE, ProductSource.CHAMGAGYEOK, String.valueOf(CHEESE_GOOD_ID), "");
        link(dslContext, OTHER_CHEESE, ProductSource.CHAMGAGYEOK, String.valueOf(OTHER_CHEESE_GOOD_ID), "");
        link(dslContext, FIVE_PACK_RAMEN, ProductSource.ONLINE, String.valueOf(RAMEN_GROUP_ID), "");
        link(dslContext, EGG, ProductSource.KAMIS, "500-9903-21", "등급란");
    }

    @Test
    @DisplayName("참가격은 매장 정가의 중앙값을 전국과 시도별로 구하고, 비교 단위인 100g 값도 구한다")
    void chamgagyeokMedianByRegion() {
        // given
        saveStores(dslContext, FIRST_STORE, 5, "11");
        saveStores(dslContext, FIRST_STORE + 5, 3, "26");
        saveStorePrices(
                dslContext,
                FRIED_RICE_GOOD_ID,
                SURVEY_DATE,
                FIRST_STORE,
                3500,
                3500,
                4280,
                4280,
                4280,
                5500,
                5500,
                5500);

        // when
        referenceService.recalculate(ProductSource.CHAMGAGYEOK, SURVEY_DATE, SURVEY_DATE);

        // then
        assertThat(references(FRIED_RICE)).hasSize(3);
        assertThat(reference(FRIED_RICE, "NATIONAL")).satisfies(national -> {
            assertThat(national.getAsOf()).isEqualTo(SURVEY_DATE);
            assertThat(national.getBasisKind()).isEqualTo("MEDIAN");
            assertThat(national.getPrice()).isEqualTo(4280);
            assertThat(national.getUnitPrice()).isEqualByComparingTo("1860.87");
            assertThat(national.getMinPrice()).isEqualTo(3500);
            assertThat(national.getMaxPrice()).isEqualTo(5500);
            assertThat(national.getSampleKind()).isEqualTo("STORES");
            assertThat(national.getSampleCount()).isEqualTo(8);
            assertThat(national.getFewSamples()).isTrue();
        });
        assertThat(reference(FRIED_RICE, "11").getPrice()).isEqualTo(4280);
        assertThat(reference(FRIED_RICE, "26").getPrice()).isEqualTo(5500);
    }

    @Test
    @DisplayName("참가격의 세일 가격과 1+1 가격은 빼고, 매장이 30곳이면 표본이 충분하다")
    void chamgagyeokUsesRegularPrices() {
        // given
        saveStorePrices(
                dslContext,
                CHEESE_GOOD_ID,
                SURVEY_DATE,
                FIRST_STORE,
                IntStream.generate(() -> 7280).limit(30).toArray());
        for (long entpId = FIRST_STORE + 30; entpId < FIRST_STORE + 70; entpId++) {
            saveStorePrice(dslContext, CHEESE_GOOD_ID, SURVEY_DATE, entpId, 5980, entpId % 2 == 0, entpId % 2 == 1);
        }

        // when
        referenceService.recalculate(ProductSource.CHAMGAGYEOK, SURVEY_DATE, SURVEY_DATE);

        // then
        assertThat(reference(CHEESE, "NATIONAL")).satisfies(national -> {
            assertThat(national.getPrice()).isEqualTo(7280);
            assertThat(national.getMinPrice()).isEqualTo(7280);
            assertThat(national.getSampleCount()).isEqualTo(30);
            assertThat(national.getFewSamples()).isFalse();
        });
    }

    @Test
    @DisplayName("일부 매장만 올라온 참가격 조사일은 기다렸다가, 매장이 모이면 원본이 바뀐 날짜가 아니어도 계산한다")
    void chamgagyeokWaitsForMostStores() {
        // given
        LocalDate today = LocalDate.now();
        LocalDate previousSurvey = today.minusDays(40);
        LocalDate collectingSurvey = today.minusDays(20);
        saveStorePrices(dslContext, CHEESE_GOOD_ID, previousSurvey, FIRST_STORE, 7280, 7280, 7280, 7280);
        saveStorePrices(dslContext, CHEESE_GOOD_ID, collectingSurvey, FIRST_STORE, 7480, 7480);

        // when: 네 매장 가운데 두 곳만 올라왔다
        referenceService.recalculate(ProductSource.CHAMGAGYEOK, today, today);

        // then
        assertThat(references(CHEESE))
                .extracting(ProductReferenceRecord::getAsOf)
                .containsExactly(previousSurvey);

        // when: 나머지 매장도 올라왔다
        saveStorePrices(dslContext, CHEESE_GOOD_ID, collectingSurvey, FIRST_STORE + 2, 7480, 7480);
        referenceService.recalculate(ProductSource.CHAMGAGYEOK, today, today);

        // then
        assertThat(references(CHEESE))
                .extracting(ProductReferenceRecord::getAsOf)
                .containsExactly(previousSurvey, collectingSurvey);
    }

    @Test
    @DisplayName("온라인은 최근 한 주에 나온 판매글을 하나씩만 세고, 한 개 값의 중앙값에 상품의 묶음 수를 곱한다")
    void onlineCountsEachListingOnce() {
        // given: 한 판매글은 날마다 나오면서 값이 내렸고, 한 판매글은 일주일 전에만 나왔다
        saveListing(dslContext, 1L, RAMEN_GROUP_ID, 5);
        saveListing(dslContext, 2L, RAMEN_GROUP_ID, 20);
        saveListing(dslContext, 3L, RAMEN_GROUP_ID, 40);
        saveListing(dslContext, 4L, RAMEN_GROUP_ID, 1);
        saveListingPrice(dslContext, 4L, LAST_PRICE_DATE.minusDays(7), 9900);
        for (int daysAgo = 6; daysAgo >= 0; daysAgo--) {
            saveListingPrice(dslContext, 1L, LAST_PRICE_DATE.minusDays(daysAgo), 7500 + daysAgo * 100);
        }
        saveListingPrice(dslContext, 2L, LAST_PRICE_DATE.minusDays(6), 18000);
        saveListingPrice(dslContext, 3L, LAST_PRICE_DATE.minusDays(2), 32000);

        // when
        referenceService.recalculate(ProductSource.ONLINE, LAST_PRICE_DATE, LAST_PRICE_DATE);

        // then: 한 개 값은 1500, 900, 800원이다
        assertThat(reference(FIVE_PACK_RAMEN, LAST_PRICE_DATE)).satisfies(national -> {
            assertThat(national.getRegionCode()).isEqualTo("NATIONAL");
            assertThat(national.getPrice()).isEqualTo(4500);
            assertThat(national.getUnitPrice()).isEqualByComparingTo("900");
            assertThat(national.getMinPrice()).isEqualTo(4000);
            assertThat(national.getMaxPrice()).isEqualTo(7500);
            assertThat(national.getSampleKind()).isEqualTo("POSTS");
            assertThat(national.getSampleCount()).isEqualTo(3);
            assertThat(national.getFewSamples()).isTrue();
        });
    }

    @Test
    @DisplayName("온라인 가격을 날짜 역순으로 받거나 같은 날을 두 번 계산해도 기준가와 표본 수가 같다")
    void onlineResultDoesNotDependOnLoadingOrder() {
        // given
        List<LocalDate> dates = LAST_PRICE_DATE
                .minusDays(9)
                .datesUntil(LAST_PRICE_DATE.plusDays(1))
                .toList();
        for (long listingId = 1; listingId <= 6; listingId++) {
            saveListing(dslContext, listingId, RAMEN_GROUP_ID, 5);
        }

        // when: 날짜 순서로 받는다
        dates.forEach(this::collectOnlinePrices);
        List<String> inOrder = describeReferences();

        // when: 모두 지우고 역순으로 받으면서 날마다 두 번씩 계산한다
        dslContext.deleteFrom(PRODUCT_REFERENCE).execute();
        dslContext.deleteFrom(ONLINE_PRICE).execute();
        for (LocalDate priceDate : dates.reversed()) {
            collectOnlinePrices(priceDate);
            referenceService.recalculate(ProductSource.ONLINE, priceDate, priceDate);
        }

        // then
        assertThat(inOrder).hasSize(dates.size());
        assertThat(describeReferences()).isEqualTo(inOrder);
    }

    @Test
    @DisplayName("KAMIS는 연결한 품종과 등급만 조사 평균을 구하고, 비교 단위인 30구 값도 구한다")
    void kamisSurveyAverage() {
        // given
        KamisVariety gradedEgg = new KamisVariety("500-9903-21", "XL10구", "등급란", 10, "구");
        KamisVariety ungradedEgg = new KamisVariety("500-9903-21", "XL10구", "일반란", 10, "구");
        saveKamisPrice(dslContext, SURVEY_DATE, gradedEgg, "1000", "", 3650);
        saveKamisPrice(dslContext, SURVEY_DATE, gradedEgg, "1101", "", 3750);
        saveKamisPrice(dslContext, SURVEY_DATE, gradedEgg, "3911", "", 3500);
        saveKamisPrice(dslContext, SURVEY_DATE, ungradedEgg, "1101", "", 3000);

        // when
        referenceService.recalculate(ProductSource.KAMIS, SURVEY_DATE, SURVEY_DATE);

        // then
        assertThat(references(EGG)).hasSize(3);
        assertThat(reference(EGG, "NATIONAL")).satisfies(national -> {
            assertThat(national.getBasisKind()).isEqualTo("SURVEY_AVG");
            assertThat(national.getPrice()).isEqualTo(3650);
            assertThat(national.getUnitPrice()).isEqualByComparingTo("10950");
            assertThat(national.getSampleKind()).isEqualTo("REGIONS");
            assertThat(national.getSampleCount()).isEqualTo(2);
            assertThat(national.getFewSamples()).isFalse();
        });
        assertThat(reference(EGG, "11").getPrice()).isEqualTo(3750);
    }

    @Test
    @DisplayName("연결을 끊은 상품의 기준가는 다시 계산할 때 없어진다")
    void removesReferencesOfUnlinkedProduct() {
        // given
        saveStorePrices(dslContext, CHEESE_GOOD_ID, SURVEY_DATE, FIRST_STORE, 7280);
        saveStorePrices(dslContext, FRIED_RICE_GOOD_ID, SURVEY_DATE, FIRST_STORE, 4280);
        referenceService.recalculate(ProductSource.CHAMGAGYEOK, SURVEY_DATE, SURVEY_DATE);
        dslContext
                .deleteFrom(PRODUCT_SOURCE_CODE)
                .where(PRODUCT_SOURCE_CODE.PRODUCT_ID.eq(CHEESE))
                .execute();

        // when
        referenceService.recalculate(ProductSource.CHAMGAGYEOK, SURVEY_DATE, SURVEY_DATE);

        // then
        assertThat(references(CHEESE)).isEmpty();
        assertThat(references(FRIED_RICE)).hasSize(1);
    }

    @Test
    @DisplayName("한 번도 계산하지 않았을 때 한 품목이 바뀌면, 다음 수집이 나머지를 빠뜨리지 않게 모든 품목의 지난 기준가를 계산한다")
    void changedItemBeforeFirstCalculation() {
        // given
        LocalDate oldSurveyDate = SURVEY_DATE.minusDays(60);
        saveStorePrices(dslContext, CHEESE_GOOD_ID, oldSurveyDate, FIRST_STORE, 7280);
        saveStorePrices(dslContext, FRIED_RICE_GOOD_ID, oldSurveyDate, FIRST_STORE, 4280);

        // when
        referenceService.recalculateChangedItems(ProductSource.CHAMGAGYEOK, Set.of(FRIED_RICE_ITEM));

        // then
        assertThat(references(FRIED_RICE)).hasSize(1);
        assertThat(references(CHEESE)).hasSize(1);
    }

    @Test
    @DisplayName("용량을 모르는 KAMIS 상품에 온라인 묶음을 연결해도 나머지 상품의 계산이 멈추지 않는다")
    void onlineProductWithoutAmount() {
        // given
        long eggGroupId = 8L;
        link(dslContext, EGG, ProductSource.ONLINE, String.valueOf(eggGroupId), "");
        saveListing(dslContext, 1L, RAMEN_GROUP_ID, 5);
        saveListing(dslContext, 2L, eggGroupId, 1);
        saveListingPrice(dslContext, 1L, LAST_PRICE_DATE, 4500);
        saveListingPrice(dslContext, 2L, LAST_PRICE_DATE, 5900);

        // when
        referenceService.recalculate(ProductSource.ONLINE, LAST_PRICE_DATE, LAST_PRICE_DATE);

        // then
        assertThat(reference(FIVE_PACK_RAMEN, LAST_PRICE_DATE).getPrice()).isEqualTo(4500);
        assertThat(reference(EGG, LAST_PRICE_DATE)).satisfies(egg -> {
            assertThat(egg.getPrice()).isEqualTo(5900);
            assertThat(egg.getUnitPrice()).isNull();
        });
    }

    @Test
    @DisplayName("온라인에서 한 개 값이 매장의 3배를 넘거나 3분의 1보다 싼 판매글은 기준가에 넣지 않는다")
    void dropsImplausibleOnlinePrices() {
        // given: 매장에서는 5개입이 4,500원이라 한 개에 900원이다
        saveStoreReference(dslContext, FIVE_PACK_RAMEN, today.minusDays(20), 4500, "900", 300);
        saveListing(dslContext, 1L, RAMEN_GROUP_ID, 5);
        saveListing(dslContext, 2L, RAMEN_GROUP_ID, 1);
        saveListing(dslContext, 3L, RAMEN_GROUP_ID, 20);
        saveListingPrice(dslContext, 1L, LAST_PRICE_DATE, 5000);
        saveListingPrice(dslContext, 2L, LAST_PRICE_DATE, 2701);
        saveListingPrice(dslContext, 3L, LAST_PRICE_DATE, 5980);

        // when
        referenceService.recalculate(ProductSource.ONLINE, LAST_PRICE_DATE, LAST_PRICE_DATE);

        // then
        assertThat(onlineReference(FIVE_PACK_RAMEN)).satisfies(online -> {
            assertThat(online.getPrice()).isEqualTo(5000);
            assertThat(online.getSampleCount()).isEqualTo(1);
        });
    }

    @Test
    @DisplayName("판매글의 마지막 값이 매장의 3배를 넘으면, 전날의 정상 값으로 되돌려 세지 않는다")
    void doesNotReviveEarlierPriceOfImplausibleListing() {
        // given
        saveStoreReference(dslContext, FIVE_PACK_RAMEN, today.minusDays(20), 4500, "900", 300);
        saveListing(dslContext, 1L, RAMEN_GROUP_ID, 1);
        saveListing(dslContext, 2L, RAMEN_GROUP_ID, 1);
        saveListingPrice(dslContext, 1L, LAST_PRICE_DATE.minusDays(1), 900);
        saveListingPrice(dslContext, 1L, LAST_PRICE_DATE, 4000);
        saveListingPrice(dslContext, 2L, LAST_PRICE_DATE, 1000);

        // when
        referenceService.recalculate(ProductSource.ONLINE, LAST_PRICE_DATE, LAST_PRICE_DATE);

        // then
        assertThat(reference(FIVE_PACK_RAMEN, LAST_PRICE_DATE)).satisfies(online -> {
            assertThat(online.getPrice()).isEqualTo(5000);
            assertThat(online.getSampleCount()).isEqualTo(1);
        });
    }

    @Test
    @DisplayName("판매글이 5개보다 적은 온라인 기준가로는 품목 범위를 만들지 않는다")
    void noOnlineRangeFromFewListings() {
        // given
        for (long listingId = 1; listingId <= 5; listingId++) {
            saveListing(dslContext, listingId, RAMEN_GROUP_ID, 5);
            if (listingId < 5) {
                saveListingPrice(dslContext, listingId, LAST_PRICE_DATE, 4500);
            }
        }

        // when, then: 판매글이 4개다
        referenceService.recalculate(ProductSource.ONLINE, LAST_PRICE_DATE, LAST_PRICE_DATE);
        assertThat(onlineReference(FIVE_PACK_RAMEN).getFewSamples()).isTrue();
        assertThat(dslContext.fetchCount(ITEM_REFERENCE)).isZero();

        // when, then: 첫날에 품목 범위가 없어도, 다음 날 수집이 첫날을 다시 계산하지 않는다
        LocalDate nextDate = LAST_PRICE_DATE.plusDays(1);
        dslContext.update(PRODUCT_REFERENCE).set(PRODUCT_REFERENCE.PRICE, 1).execute();
        saveListingPrice(dslContext, 1L, nextDate, 4500);
        referenceService.recalculate(ProductSource.ONLINE, nextDate, nextDate);
        assertThat(reference(FIVE_PACK_RAMEN, LAST_PRICE_DATE).getPrice()).isEqualTo(1);

        // when, then: 판매글이 5개다
        saveListingPrice(dslContext, 5L, nextDate, 4500);
        referenceService.recalculate(ProductSource.ONLINE, nextDate, nextDate);
        assertThat(dslContext.fetchSingle(ITEM_REFERENCE)).satisfies(range -> {
            assertThat(range.getAsOf()).isEqualTo(nextDate);
            assertThat(range.getSampleCount()).isEqualTo(1);
        });
    }

    @Test
    @DisplayName("참가격을 새로 받으면, 그 전에 계산한 온라인 기준가에서도 이상값을 뺀다")
    void rechecksOnlinePricesAfterStorePrices() {
        // given
        LocalDate onlineDate = today.minusDays(3);
        saveListing(dslContext, 1L, RAMEN_GROUP_ID, 1);
        saveListingPrice(dslContext, 1L, onlineDate, 9550);
        referenceService.recalculate(ProductSource.ONLINE, onlineDate, onlineDate);
        assertThat(onlineReference(FIVE_PACK_RAMEN).getPrice()).isEqualTo(47750);
        saveStoreReference(dslContext, FIVE_PACK_RAMEN, today.minusDays(60), 4500, "900", 300);

        // when
        referenceService.recalculateAfterCollection(
                new PricesCollected(FetchSource.CHAMGAGYEOK_PRICE, 1L, FetchParams.ofDates(today, today)));

        // then
        assertThat(references(FIVE_PACK_RAMEN))
                .extracting(ProductReferenceRecord::getSource)
                .containsExactly("CHAMGAGYEOK");
    }

    @Test
    @DisplayName("온라인 판매글이 모두 매장 값과 크게 다르면 온라인 기준가가 없다")
    void noOnlineReferenceWhenEveryListingIsImplausible() {
        // given
        saveStoreReference(dslContext, FIVE_PACK_RAMEN, today.minusDays(20), 4500, "900", 300);
        saveListing(dslContext, 1L, RAMEN_GROUP_ID, 1);
        saveListingPrice(dslContext, 1L, LAST_PRICE_DATE, 9550);

        // when
        referenceService.recalculate(ProductSource.ONLINE, LAST_PRICE_DATE, LAST_PRICE_DATE);

        // then
        assertThat(references(FIVE_PACK_RAMEN))
                .extracting(ProductReferenceRecord::getSource)
                .containsExactly("CHAMGAGYEOK");
    }

    @Test
    @DisplayName("참가격 판정 폭은 최근 매장 가격의 절반이 들어오는 폭이고, 한 품목을 다시 계산해도 다른 품목의 폭은 그대로다")
    void measuresChamgagyeokBand() {
        // given: 매장 80곳이 8,000원부터 12,000원까지 고르게 판다
        LocalDate surveyDate = today.minusDays(40);
        int[] cheesePrices =
                IntStream.range(0, 80).map(index -> 8000 + index % 5 * 1000).toArray();
        saveStorePrices(dslContext, CHEESE_GOOD_ID, surveyDate, FIRST_STORE, cheesePrices);
        saveStorePrices(
                dslContext,
                FRIED_RICE_GOOD_ID,
                surveyDate,
                FIRST_STORE,
                IntStream.generate(() -> 4280).limit(59).toArray());

        saveStorePrices(
                dslContext,
                OTHER_CHEESE_GOOD_ID,
                surveyDate,
                FIRST_STORE,
                IntStream.generate(() -> 5000).limit(29).toArray());

        // when
        referenceService.recalculate(ProductSource.CHAMGAGYEOK, surveyDate, surveyDate);
        referenceService.recalculateChangedItems(ProductSource.CHAMGAGYEOK, Set.of(FRIED_RICE_ITEM));

        // then: 매장이 59곳인 볶음밥은 폭이 없고, 매장이 29곳뿐인 다른 치즈는 치즈의 폭에 넣지 않는다
        assertThat(dslContext.fetchSingle(ITEM_JUDGE_BAND)).satisfies(band -> {
            assertThat(band.getItemId()).isEqualTo(CHEESE_ITEM);
            assertThat(band.getSource()).isEqualTo("CHAMGAGYEOK");
            assertThat(band.getBandPct()).isEqualByComparingTo("10.0");
            assertThat(band.getSampleCount()).isEqualTo(80);
        });
    }

    @Test
    @DisplayName("KAMIS 판정 폭은 최근 28일의 시장 값으로 구하고, 조사가 끊기면 없어진다")
    void measuresKamisBand() {
        // given
        KamisVariety zucchini = new KamisVariety("200-224-01", "애호박", "상품", 1, "개");
        LocalDate surveyDate = today.minusDays(28);
        for (int market = 0; market < 60; market++) {
            saveKamisPrice(dslContext, surveyDate, zucchini, "1101", String.valueOf(market), 1600 + market % 2 * 800);
            saveKamisPrice(dslContext, surveyDate.minusDays(1), zucchini, "1101", String.valueOf(market), 2000);
        }
        linkItem(ZUCCHINI_ITEM, "200-224");

        // when
        referenceService.recalculate(ProductSource.KAMIS, surveyDate, surveyDate);

        // then
        assertThat(dslContext.fetchSingle(ITEM_JUDGE_BAND)).satisfies(band -> {
            assertThat(band.getItemId()).isEqualTo(ZUCCHINI_ITEM);
            assertThat(band.getBandPct()).isEqualByComparingTo("20.0");
            assertThat(band.getSampleCount()).isEqualTo(60);
        });

        // when
        dslContext
                .deleteFrom(KAMIS_PRICE)
                .where(KAMIS_PRICE.SURVEY_DATE.eq(surveyDate))
                .execute();
        referenceService.recalculate(ProductSource.KAMIS, surveyDate, surveyDate);

        // then
        assertThat(dslContext.fetchCount(ITEM_JUDGE_BAND)).isZero();
    }

    @Test
    @DisplayName("온라인 판정 폭은 판매글이 5개 이상인 상품만 모아 구한다")
    void measuresOnlineBand() {
        // given: 신라면의 판매글 10개와, 판매글이 하나뿐인 다른 라면이 있다
        long otherRamen = 81L;
        long otherGroupId = 9L;
        link(dslContext, otherRamen, ProductSource.ONLINE, String.valueOf(otherGroupId), "");
        LocalDate priceDate = today.minusDays(12);
        for (long listingId = 1; listingId <= 10; listingId++) {
            saveListing(dslContext, listingId, RAMEN_GROUP_ID, 1);
            saveListingPrice(dslContext, listingId, priceDate, (int) (800 + listingId % 2 * 200));
        }
        saveListing(dslContext, 11L, otherGroupId, 1);
        saveListingPrice(dslContext, 11L, priceDate, 700);

        // when
        referenceService.recalculate(ProductSource.ONLINE, priceDate, priceDate);

        // then
        assertThat(dslContext.fetchSingle(ITEM_JUDGE_BAND)).satisfies(band -> {
            assertThat(band.getItemId()).isEqualTo(RAMEN_ITEM);
            assertThat(band.getSource()).isEqualTo("ONLINE");
            assertThat(band.getBandPct()).isEqualByComparingTo("11.1");
            assertThat(band.getSampleCount()).isEqualTo(10);
        });
    }

    private void linkItem(long itemId, String code) {
        dslContext
                .insertInto(ITEM_SOURCE_CODE)
                .set(ITEM_SOURCE_CODE.ITEM_ID, itemId)
                .set(ITEM_SOURCE_CODE.SOURCE, "KAMIS")
                .set(ITEM_SOURCE_CODE.CODE, code)
                .execute();
    }

    private ProductReferenceRecord onlineReference(long productId) {
        return dslContext.fetchSingle(
                PRODUCT_REFERENCE, PRODUCT_REFERENCE.PRODUCT_ID.eq(productId), PRODUCT_REFERENCE.SOURCE.eq("ONLINE"));
    }

    private void collectOnlinePrices(LocalDate priceDate) {
        for (long listingId = 1; listingId <= 6; listingId++) {
            if ((priceDate.getDayOfMonth() + listingId) % 3 != 0) {
                saveListingPrice(dslContext, listingId, priceDate, (int)
                        (5000 + listingId * 300 + priceDate.getDayOfMonth() * 10));
            }
        }
        referenceService.recalculate(ProductSource.ONLINE, priceDate, priceDate);
    }

    private List<String> describeReferences() {
        return dslContext
                .selectFrom(PRODUCT_REFERENCE)
                .orderBy(PRODUCT_REFERENCE.AS_OF)
                .fetch(reference ->
                        "%s %d원 %d개".formatted(reference.getAsOf(), reference.getPrice(), reference.getSampleCount()));
    }

    private List<ProductReferenceRecord> references(long productId) {
        return dslContext
                .selectFrom(PRODUCT_REFERENCE)
                .where(PRODUCT_REFERENCE.PRODUCT_ID.eq(productId))
                .orderBy(PRODUCT_REFERENCE.AS_OF)
                .fetch();
    }

    private ProductReferenceRecord reference(long productId, String regionCode) {
        return dslContext.fetchSingle(
                PRODUCT_REFERENCE,
                PRODUCT_REFERENCE.PRODUCT_ID.eq(productId),
                PRODUCT_REFERENCE.REGION_CODE.eq(regionCode));
    }

    private ProductReferenceRecord reference(long productId, LocalDate asOf) {
        return dslContext.fetchSingle(
                PRODUCT_REFERENCE, PRODUCT_REFERENCE.PRODUCT_ID.eq(productId), PRODUCT_REFERENCE.AS_OF.eq(asOf));
    }
}
