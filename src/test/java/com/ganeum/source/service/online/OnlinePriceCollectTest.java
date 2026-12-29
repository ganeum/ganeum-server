package com.ganeum.source.service.online;

import static com.ganeum.global.jooq.Tables.ONLINE_LISTING;
import static com.ganeum.global.jooq.Tables.ONLINE_LISTING_ITEM;
import static com.ganeum.global.jooq.Tables.ONLINE_PRICE;
import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.SourceApiStub.ReceivedRequest;
import com.ganeum.SourceApiStub.StubbedResponse;
import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.entity.FetchStatus;
import com.ganeum.source.entity.SourceFetch;
import com.ganeum.source.repository.command.SourceFetchRepository;
import com.ganeum.source.service.CollectionService;
import com.ganeum.source.service.FetchParams;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;
import org.jooq.Record;
import org.jooq.Table;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@DisplayName("온라인 가격 수집")
class OnlinePriceCollectTest extends IntegrationTestSupport {

    static final String ITEMS = "/online/getPriceItemList";
    static final String PRICES = "/online/getPriceInfo";
    static final String RAMEN = "A01109";
    static final String SNACK = "A01201";
    static final LocalDate FIRST_DAY = LocalDate.of(2026, 12, 17);
    static final LocalDate SECOND_DAY = FIRST_DAY.plusDays(1);

    static final List<Price> PRICE_LIST = List.of(
            new Price(RAMEN, 100, "신라면 120g 5개", 4500, 4300),
            new Price(RAMEN, 100, "신라면 120G 5개", 4600, 4600),
            new Price(RAMEN, 200, "라면땅 50g &amp; 별사탕", 1000, 1000),
            new Price(SNACK, 200, "라면땅 50g &amp; 별사탕", 1000, 1000),
            new Price(RAMEN, 300, "뿌셔뿌셔 90g", 1500, 1200),
            new Price(SNACK, 300, "뿌셔뿌셔 90g", 1300, 1300));

    @Autowired
    CollectionService collectionService;

    @Autowired
    SourceFetchRepository sourceFetchRepository;

    @BeforeEach
    void setUpItems() {
        SOURCE_API.respond(ITEMS, """
                <response><body><items><item><rn>1</rn><ic>%s</ic><in>라면</in></item>
                <item><rn>2</rn><ic>%s</ic><in>과자</in></item></items><totalCount>402</totalCount></body></response>
                """.formatted(RAMEN, SNACK));
        respondPrices(PRICE_LIST);
    }

    @Test
    @DisplayName("번호가 같아도 이름이 다르면 다른 판매글이고, 여러 품목에 나온 판매글은 하나로 합쳐 낮은 가격을 쓴다")
    void mergesRowsIntoListings() {
        // when
        SourceFetch sourceFetch = collect(FIRST_DAY);

        // then
        assertThat(sourceFetch.getStatus()).isEqualTo(FetchStatus.SUCCEEDED);
        assertThat(sourceFetch.getRowCount()).isEqualTo(4);
        assertThat(sourceFetch.getSkippedCount()).isEqualTo(2);
        assertThat(savedPrices())
                .containsExactly(
                        "100 신라면 120G 5개 2026-12-17 4600 4600",
                        "100 신라면 120g 5개 2026-12-17 4500 4300",
                        "200 라면땅 50g & 별사탕 2026-12-17 1000 1000",
                        "300 뿌셔뿌셔 90g 2026-12-17 1300 1300");
        assertThat(dslContext.fetchCount(ONLINE_LISTING_ITEM)).isEqualTo(6);
    }

    @Test
    @DisplayName("날짜 순서, 응답 순서, 받은 횟수가 달라도 저장된 결과가 같다")
    void resultDoesNotDependOnOrder() throws IOException {
        // given: 날짜 순서대로 한 번씩 받은 결과
        collect(FIRST_DAY);
        collect(SECOND_DAY);
        List<String> expectedPrices = savedPrices();
        List<String> expectedListings = savedListings();
        deleteOnlineTables();
        cleanRawFiles();

        // when: 응답 순서를 뒤집고, 나중 날짜부터, 같은 날짜를 두 번씩 받는다
        respondPrices(PRICE_LIST.reversed());
        collect(SECOND_DAY);
        collect(SECOND_DAY);
        collect(FIRST_DAY);
        collect(FIRST_DAY);

        // then
        assertThat(savedPrices()).isEqualTo(expectedPrices);
        assertThat(savedListings()).isEqualTo(expectedListings);
        assertThat(savedListings()).allSatisfy(listing -> assertThat(listing).endsWith("2026-12-17 2026-12-18"));
    }

    @Test
    @DisplayName("보관한 원본이 있으면 API를 부르지 않고 원본만으로 다시 넣는다")
    void loadsAgainFromRawFile() {
        // given: 원본을 보관한 뒤 MySQL의 값이 사라졌다
        SourceFetch firstFetch = collect(FIRST_DAY);
        List<String> expectedPrices = savedPrices();
        deleteOnlineTables();
        SOURCE_API.reset();

        // when
        SourceFetch secondFetch = collect(FIRST_DAY);

        // then
        assertThat(secondFetch.getStatus()).isEqualTo(FetchStatus.SUCCEEDED);
        assertThat(savedPrices()).isEqualTo(expectedPrices);
        assertThat(SOURCE_API.receivedRequests()).isEmpty();
        assertThat(rawFiles())
                .containsExactly(
                        "online-price/price_date=2026-12-17/fetch_id=" + firstFetch.getId() + "/prices.csv.gz");
    }

    @Test
    @DisplayName("받다가 실패하면 원본도 가격도 남기지 않고, 다시 받을 때 처음부터 부른다")
    void failureWhileReceivingLeavesNothing() {
        // given
        SOURCE_API.respond(PRICES, query -> {
            if (query.get("itemCode").equals(SNACK)) {
                return new StubbedResponse(500, "");
            }
            return prices(RAMEN, FIRST_DAY, PRICE_LIST);
        });

        // when
        SourceFetch failedFetch = collect(FIRST_DAY);

        // then
        assertThat(failedFetch.getStatus()).isEqualTo(FetchStatus.FAILED);
        assertThat(rawFiles()).isEmpty();
        assertThat(savedPrices()).isEmpty();

        // when: 출처가 나은 뒤 다시 받는다
        SOURCE_API.reset();
        setUpItems();
        SourceFetch retriedFetch = collect(FIRST_DAY);

        // then
        assertThat(retriedFetch.getRowCount()).isEqualTo(4);
        assertThat(SOURCE_API.receivedRequests())
                .extracting(ReceivedRequest::path)
                .contains(ITEMS, PRICES);
    }

    @Test
    @DisplayName("이름이 너무 길거나 가격이 이상한 판매글은 건너뛰고 나머지를 저장한다")
    void skipsUnstorableListings() {
        // given
        List<Price> prices = new ArrayList<>(PRICE_LIST);
        prices.add(new Price(RAMEN, 400, "가".repeat(301), 1000, 1000));
        prices.add(new Price(RAMEN, 500, "열라면 120g", -1, -1));
        respondPrices(prices);

        // when
        SourceFetch sourceFetch = collect(FIRST_DAY);

        // then
        assertThat(sourceFetch.getStatus()).isEqualTo(FetchStatus.SUCCEEDED);
        assertThat(sourceFetch.getRowCount()).isEqualTo(4);
        assertThat(sourceFetch.getSkippedCount()).isEqualTo(4);
    }

    @Test
    @DisplayName("다른 날의 가격이 오면 원본을 보관하지 않고 실패해서, 출처가 고쳐지면 다시 받을 수 있다")
    void wrongDateIsNotArchived() {
        // given
        SOURCE_API.respond(PRICES, query -> prices(query.get("itemCode"), SECOND_DAY, PRICE_LIST));

        // when: 17일을 불렀는데 18일 가격이 온다
        SourceFetch failedFetch = collect(FIRST_DAY);

        // then
        assertThat(failedFetch.getError()).contains("2026-12-17", "2026-12-18");
        assertThat(rawFiles()).isEmpty();

        // when: 출처가 고쳐졌다
        respondPrices(PRICE_LIST);

        // then
        assertThat(collect(FIRST_DAY).getStatus()).isEqualTo(FetchStatus.SUCCEEDED);
    }

    @Test
    @DisplayName("원본이 여러 개면 회차 번호가 가장 큰 것으로 넣는다")
    void usesLatestRawFile() throws IOException {
        // given: 이름순으로는 9가 10보다 뒤에 온다
        collect(FIRST_DAY);
        Path dateDirectory = RAW_FILE_DIRECTORY.resolve("online-price/price_date=2026-12-17");
        Path rawFile = RAW_FILE_DIRECTORY.resolve(rawFiles().getFirst());
        Path oldDirectory = Files.createDirectories(dateDirectory.resolve("fetch_id=999999999"));
        Files.writeString(oldDirectory.resolve("prices.csv.gz"), "읽을 수 없는 옛 원본");
        Path latestDirectory = Files.createDirectories(dateDirectory.resolve("fetch_id=1000000000"));
        Files.copy(rawFile, latestDirectory.resolve("prices.csv.gz"));
        deleteOnlineTables();

        // when
        SourceFetch sourceFetch = collect(FIRST_DAY);

        // then
        assertThat(sourceFetch.getStatus()).isEqualTo(FetchStatus.SUCCEEDED);
        assertThat(sourceFetch.getRowCount()).isEqualTo(4);
    }

    @Test
    @DisplayName("아직 올라오지 않은 날은 0건으로 끝내고 원본을 만들지 않는다")
    void unpublishedDayLeavesNoRawFile() {
        // given
        SOURCE_API.respond(PRICES, "<response><header><resultCode>21</resultCode></header></response>");

        // when
        SourceFetch sourceFetch = collect(FIRST_DAY);

        // then
        assertThat(sourceFetch.getStatus()).isEqualTo(FetchStatus.SUCCEEDED);
        assertThat(sourceFetch.getRowCount()).isZero();
        assertThat(rawFiles()).isEmpty();
    }

    private SourceFetch collect(LocalDate priceDate) {
        long fetchId = collectionService.collect(FetchSource.ONLINE_PRICE, FetchParams.ofDates(priceDate, priceDate));
        return sourceFetchRepository.findById(fetchId).orElseThrow();
    }

    private void respondPrices(List<Price> prices) {
        SOURCE_API.respond(
                PRICES,
                query -> prices(query.get("itemCode"), LocalDate.parse(isoDate(query.get("startDate"))), prices));
    }

    private static StubbedResponse prices(String itemCode, LocalDate priceDate, List<Price> prices) {
        List<String> items = prices.stream()
                .filter(price -> price.itemCode().equals(itemCode))
                .map(price ->
                        """
                        <item><pi>%d</pi><pn>%s</pn><sp>%d</sp><dp>%d</dp><bp>0</bp><sd>%s</sd></item>
                        """.formatted(price.pi(), price.name(), price.salePrice(), price.discountPrice(), priceDate))
                .toList();
        return new StubbedResponse(
                200,
                "<response><body><ic>" + itemCode + "</ic><items>" + String.join("", items) + "</items><totalCount>"
                        + items.size() + "</totalCount></body></response>");
    }

    private static String isoDate(String basicDate) {
        return basicDate.substring(0, 4) + "-" + basicDate.substring(4, 6) + "-" + basicDate.substring(6);
    }

    private List<String> savedPrices() {
        return dslContext
                .select(
                        ONLINE_LISTING.PI,
                        ONLINE_LISTING.NAME,
                        ONLINE_PRICE.PRICE_DATE,
                        ONLINE_PRICE.SALE_PRICE,
                        ONLINE_PRICE.DISCOUNT_PRICE)
                .from(ONLINE_PRICE)
                .join(ONLINE_LISTING)
                .on(ONLINE_LISTING.ID.eq(ONLINE_PRICE.LISTING_ID))
                .orderBy(ONLINE_LISTING.PI, ONLINE_LISTING.NAME, ONLINE_PRICE.PRICE_DATE)
                .fetch(OnlinePriceCollectTest::joinValues);
    }

    private List<String> savedListings() {
        return dslContext
                .select(
                        ONLINE_LISTING.PI,
                        ONLINE_LISTING.NAME,
                        ONLINE_LISTING_ITEM.ITEM_CODE,
                        ONLINE_LISTING_ITEM.FIRST_SEEN,
                        ONLINE_LISTING.FIRST_SEEN,
                        ONLINE_LISTING.LAST_SEEN)
                .from(ONLINE_LISTING)
                .join(ONLINE_LISTING_ITEM)
                .on(ONLINE_LISTING_ITEM.LISTING_ID.eq(ONLINE_LISTING.ID))
                .orderBy(ONLINE_LISTING.PI, ONLINE_LISTING.NAME, ONLINE_LISTING_ITEM.ITEM_CODE)
                .fetch(OnlinePriceCollectTest::joinValues);
    }

    private static String joinValues(Record listing) {
        return String.join(
                " ", listing.intoList().stream().map(Object::toString).toList());
    }

    private void deleteOnlineTables() {
        for (Table<?> table : List.of(ONLINE_PRICE, ONLINE_LISTING_ITEM, ONLINE_LISTING)) {
            dslContext.deleteFrom(table).execute();
        }
    }

    private static List<String> rawFiles() {
        if (!Files.exists(RAW_FILE_DIRECTORY)) {
            return List.of();
        }
        try (Stream<Path> files = Files.walk(RAW_FILE_DIRECTORY)) {
            return files.filter(Files::isRegularFile)
                    .map(file -> RAW_FILE_DIRECTORY.relativize(file).toString())
                    .toList();
        } catch (IOException exception) {
            throw new UncheckedIOException(exception);
        }
    }

    private record Price(String itemCode, long pi, String name, int salePrice, int discountPrice) {}
}
