package com.ganeum.source.controller;

import static com.ganeum.global.jooq.Tables.CHAMGAGYEOK_PRICE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.account.MemberFixture;
import com.ganeum.account.service.AccessTokenService;
import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.entity.FetchStatus;
import com.ganeum.source.entity.SourceFetch;
import com.ganeum.source.repository.bulk.ChamgagyeokBulkRepository;
import com.ganeum.source.repository.bulk.ChamgagyeokBulkRepository.ChamgagyeokProduct;
import com.ganeum.source.repository.bulk.ChamgagyeokBulkRepository.ChamgagyeokStore;
import com.ganeum.source.repository.bulk.ChamgagyeokBulkRepository.StorePrice;
import com.ganeum.source.repository.command.SourceFetchRepository;
import com.ganeum.source.service.FetchParams;
import com.ganeum.source.service.SourceFetchService;
import com.jayway.jsonpath.JsonPath;
import java.math.BigDecimal;
import java.nio.charset.Charset;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.servlet.ResultActions;

@DisplayName("참가격 과거 CSV 적재 API")
class AdminChamgagyeokCsvApiTest extends IntegrationTestSupport {

    static final String CSV = "/api/v1/admin/chamgagyeok-csv";
    static final LocalDate SURVEY_DATE = LocalDate.of(2026, 10, 9);
    static final long EARLIER_FETCH_ID = 999_999L;
    static final long PEANUT = 1L;
    static final long INHU = 10L;
    static final long MEMBER_ID = 7L;

    @Autowired
    AccessTokenService accessTokenService;

    @Autowired
    SourceFetchRepository sourceFetchRepository;

    @Autowired
    SourceFetchService sourceFetchService;

    @Autowired
    ChamgagyeokBulkRepository chamgagyeokBulkRepository;

    @BeforeEach
    void setUpProductsAndStores() {
        MemberFixture.save(dslContext, ADMIN_ID);
        chamgagyeokBulkRepository.overwriteProducts(
                EARLIER_FETCH_ID,
                List.of(new ChamgagyeokProduct(
                        PEANUT, "머거본 볶음땅콩(300g)", "030204014", BigDecimal.valueOf(300), "G", null)));
        chamgagyeokBulkRepository.overwriteStores(
                EARLIER_FETCH_ID,
                List.of(
                        store(INHU, "롯데슈퍼인후점"),
                        store(20L, "이마트광주점"),
                        store(21L, "이마트광주점"),
                        store(30L, "GS더프레시여수점"),
                        store(31L, "GS더프레시여수점")));
    }

    @Test
    @DisplayName("이름으로 상품과 매장을 찾아 저장하고, 못 찾은 행은 건너뛴 수에 센다")
    void savesMatchedRowsAndCountsOthers() throws Exception {
        // when
        ResultActions response = upload(ADMIN_ID, """
                상품명,조사일,판매가격,판매업소,제조사,세일여부,원플러스원
                머거본 볶음땅콩(300g),2026-10-09,5390,롯데슈퍼인후점,,Y,
                머거본 볶음땅콩(300g),2026-10-09,5390,없어진매장,,,
                없어진 상품,2026-10-09,1000,롯데슈퍼인후점,,,
                """);

        // then
        response.andExpect(status().isAccepted());
        SourceFetch sourceFetch = finishedFetch(response);
        assertThat(sourceFetch.getStatus()).isEqualTo(FetchStatus.SUCCEEDED);
        assertThat(sourceFetch.getRowCount()).isOne();
        assertThat(sourceFetch.getSkippedCount()).isEqualTo(2);
        assertThat(sourceFetch.getParams()).contains("2026년 10월.csv");
        assertThat(dslContext.fetchSingle(CHAMGAGYEOK_PRICE)).satisfies(price -> {
            assertThat(price.getGoodId()).isEqualTo(PEANUT);
            assertThat(price.getEntpId()).isEqualTo(INHU);
            assertThat(price.getDiscounted()).isTrue();
            assertThat(price.getPlusOne()).isFalse();
        });
    }

    @Test
    @DisplayName("이름이 같은 매장이 여럿이면 가격이 있는 번호에 넣고, 정할 수 없으면 건너뛴다")
    void duplicatedStoreNameUsesStoreWithPrices() throws Exception {
        // given: 이마트광주점은 21번만 가격이 있고, GS더프레시여수점은 둘 다 없다
        chamgagyeokBulkRepository.addPrices(
                EARLIER_FETCH_ID,
                List.of(new StorePrice(SURVEY_DATE, PEANUT, 21L, 5000, false, false, null, null, null)));

        // when
        ResultActions response = upload(ADMIN_ID, """
                상품명,조사일,판매가격,판매업소,제조사,세일여부,원플러스원
                머거본 볶음땅콩(300g),2026-09-11,5390,이마트광주점,,,
                머거본 볶음땅콩(300g),2026-09-11,5390,GS더프레시여수점,,,
                """);

        // then
        SourceFetch sourceFetch = finishedFetch(response);
        assertThat(sourceFetch.getSkippedCount()).isOne();
        assertThat(dslContext
                        .select(CHAMGAGYEOK_PRICE.ENTP_ID)
                        .from(CHAMGAGYEOK_PRICE)
                        .where(CHAMGAGYEOK_PRICE.SOURCE_FETCH_ID.eq(sourceFetch.getId()))
                        .fetch(CHAMGAGYEOK_PRICE.ENTP_ID))
                .containsExactly(21L);
    }

    @Test
    @DisplayName("이름이 같은 상품이 둘이면 그 행만 건너뛰고 나머지는 저장한다")
    void duplicatedProductNameIsSkipped() throws Exception {
        // given
        chamgagyeokBulkRepository.overwriteProducts(
                EARLIER_FETCH_ID,
                List.of(
                        new ChamgagyeokProduct(2L, "다시 등록한 땅콩(100g)", "030204014", BigDecimal.valueOf(100), "G", null),
                        new ChamgagyeokProduct(
                                3L, "다시 등록한 땅콩(100g)", "030204014", BigDecimal.valueOf(100), "G", null)));

        // when
        ResultActions response = upload(ADMIN_ID, """
                상품명,조사일,판매가격,판매업소,제조사,세일여부,원플러스원
                다시 등록한 땅콩(100g),2026-10-09,2000,롯데슈퍼인후점,,,
                머거본 볶음땅콩(300g),2026-10-09,5390,롯데슈퍼인후점,,,
                """);

        // then
        SourceFetch sourceFetch = finishedFetch(response);
        assertThat(sourceFetch.getRowCount()).isOne();
        assertThat(sourceFetch.getSkippedCount()).isOne();
    }

    @Test
    @DisplayName("같은 파일을 다시 올려도 API로 받은 가격은 바뀌지 않는다")
    void uploadingAgainKeepsExistingPrices() throws Exception {
        // given
        chamgagyeokBulkRepository.addPrices(
                EARLIER_FETCH_ID,
                List.of(new StorePrice(SURVEY_DATE, PEANUT, INHU, 5000, false, false, null, null, null)));

        // when
        ResultActions response = upload(ADMIN_ID, """
                상품명,조사일,판매가격,판매업소,제조사,세일여부,원플러스원
                머거본 볶음땅콩(300g),2026-10-09,5390,롯데슈퍼인후점,,Y,
                """);

        // then
        assertThat(finishedFetch(response).getRowCount()).isZero();
        assertThat(dslContext.fetchSingle(CHAMGAGYEOK_PRICE).getPrice()).isEqualTo(5000);
    }

    @Test
    @DisplayName("참가격 CSV가 아니면 회차가 실패로 남는다")
    void otherFileFails() throws Exception {
        // when
        ResultActions response = upload(ADMIN_ID, "이름,값\n가,나\n");

        // then
        SourceFetch sourceFetch = finishedFetch(response);
        assertThat(sourceFetch.getStatus()).isEqualTo(FetchStatus.FAILED);
        assertThat(sourceFetch.getError()).contains("상품명 칸이 없어요");
    }

    @Test
    @DisplayName("앞의 CSV를 넣는 중이면 409, 관리자가 아니면 403이다")
    void rejectsRunningAndNonAdmin() throws Exception {
        // given
        MemberFixture.save(dslContext, MEMBER_ID);
        sourceFetchService.start(FetchSource.CHAMGAGYEOK_CSV, FetchParams.ofFile("앞의 파일.csv"));

        // when
        ResultActions runningResponse = upload(ADMIN_ID, "상품명\n");
        ResultActions memberResponse = upload(MEMBER_ID, "상품명\n");

        // then
        runningResponse
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("ERR_CONFLICT"));
        memberResponse.andExpect(status().isForbidden());
    }

    private ResultActions upload(long accountId, String csv) throws Exception {
        return mockMvc.perform(post(CSV)
                .param("fileName", "2026년 10월.csv")
                .contentType("text/csv")
                .content(csv.getBytes(Charset.forName("MS949")))
                .header(HttpHeaders.AUTHORIZATION, "Bearer " + accessTokenService.issueAccessToken(accountId)));
    }

    private SourceFetch finishedFetch(ResultActions response) throws Exception {
        Number fetchId = JsonPath.read(response.andReturn().getResponse().getContentAsString(), "$.data.fetchId");
        return await().until(
                        () -> sourceFetchRepository
                                .findById(fetchId.longValue())
                                .orElseThrow(),
                        sourceFetch -> sourceFetch.getStatus() != FetchStatus.RUNNING);
    }

    private static ChamgagyeokStore store(long entpId, String name) {
        return new ChamgagyeokStore(entpId, name, "슈퍼마켓", null, "52", null);
    }
}
