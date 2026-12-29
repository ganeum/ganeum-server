package com.ganeum.source.service.chamgagyeok;

import static com.ganeum.global.jooq.Tables.CHAMGAGYEOK_GOOD;
import static com.ganeum.global.jooq.Tables.CHAMGAGYEOK_STORE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.SourceApiStub.StubbedResponse;
import com.ganeum.global.error.ApiException;
import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.entity.FetchStatus;
import com.ganeum.source.entity.SourceFetch;
import com.ganeum.source.repository.command.SourceFetchRepository;
import com.ganeum.source.service.CollectionService;
import com.ganeum.source.service.FetchParams;
import com.ganeum.source.service.SourceFetchService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@DisplayName("참가격 상품과 매장 정보 수집")
class ChamgagyeokInfoCollectTest extends IntegrationTestSupport {

    static final String PRODUCTS = "/getProductInfoSvc.do";
    static final String STORES = "/getStoreInfoSvc.do";

    static final String PRODUCT = """
            <item><goodId>1100</goodId><goodName>%s</goodName><productEntpCode>519</productEntpCode>
              <goodUnitDivCode>G</goodUnitDivCode><goodBaseCnt>10</goodBaseCnt><goodSmlclsCode>030204014</goodSmlclsCode>
              <goodTotalCnt>108</goodTotalCnt><goodTotalDivCode>G</goodTotalDivCode></item>
            """;

    @Autowired
    CollectionService collectionService;

    @Autowired
    SourceFetchService sourceFetchService;

    @Autowired
    SourceFetchRepository sourceFetchRepository;

    @Test
    @DisplayName("상품을 저장하고 회차를 성공으로 끝낸다. 다시 받으면 행이 늘지 않고 최신 값으로 바뀐다")
    void productsAreOverwritten() {
        // given
        SOURCE_API.respond(PRODUCTS, response(PRODUCT.formatted("청정원 카레여왕 구운마늘&amp;양파(108g)")));

        // when: 처음 받는다
        SourceFetch firstFetch = collect(FetchSource.CHAMGAGYEOK_GOOD);

        // then
        assertThat(firstFetch.getStatus()).isEqualTo(FetchStatus.SUCCEEDED);
        assertThat(firstFetch.getRowCount()).isOne();
        assertThat(firstFetch.getFinishedAt()).isNotNull();
        assertThat(dslContext.fetchValue(CHAMGAGYEOK_GOOD.NAME)).isEqualTo("청정원 카레여왕 구운마늘&양파(108g)");

        // when: 이름이 바뀐 뒤 다시 받는다
        SOURCE_API.respond(PRODUCTS, response(PRODUCT.formatted("청정원 카레여왕(108g)")));
        SourceFetch secondFetch = collect(FetchSource.CHAMGAGYEOK_GOOD);

        // then
        assertThat(dslContext.fetchSingle(CHAMGAGYEOK_GOOD)).satisfies(product -> {
            assertThat(product.getName()).isEqualTo("청정원 카레여왕(108g)");
            assertThat(product.getSourceFetchId()).isEqualTo(secondFetch.getId());
        });
    }

    @Test
    @DisplayName("매장의 업태와 시도를 가늠이 쓰는 값으로 바꿔 저장한다")
    void storesUseReadableTypeAndSidoCode() {
        // given
        SOURCE_API.respond(STORES, response("""
                <iros.openapi.service.vo.entpInfoVO><entpId>10</entpId><entpName>이마트부천점</entpName>
                  <entpTypeCode>LM</entpTypeCode><entpAreaCode>020900000</entpAreaCode>
                  <areaDetailCode>020917000</areaDetailCode><plmkAddrBasic>경기 부천시 심곡본동</plmkAddrBasic>
                  <roadAddrBasic>경기 부천시 부천로 1</roadAddrBasic><roadAddrDetail>(심곡본동)</roadAddrDetail>
                </iros.openapi.service.vo.entpInfoVO>
                <iros.openapi.service.vo.entpInfoVO><entpId>2227</entpId><entpName>이마트여수점</entpName>
                  <entpTypeCode>NEW</entpTypeCode><entpAreaCode>021800000</entpAreaCode>
                  <plmkAddrBasic>전남 여수시 국동</plmkAddrBasic>
                </iros.openapi.service.vo.entpInfoVO>
                """));

        // when
        SourceFetch sourceFetch = collect(FetchSource.CHAMGAGYEOK_STORE);

        // then
        assertThat(sourceFetch.getStatus()).isEqualTo(FetchStatus.SUCCEEDED);
        assertThat(dslContext
                        .selectFrom(CHAMGAGYEOK_STORE)
                        .orderBy(CHAMGAGYEOK_STORE.ENTP_ID)
                        .fetch())
                .satisfiesExactly(
                        store -> {
                            assertThat(store.getStoreType()).isEqualTo("대형마트");
                            assertThat(store.getSidoCode()).isEqualTo("41");
                            assertThat(store.getAreaCode()).isEqualTo("020917000");
                            assertThat(store.getAddress()).isEqualTo("경기 부천시 부천로 1 (심곡본동)");
                        },
                        store -> {
                            assertThat(store.getStoreType()).isEqualTo("NEW");
                            assertThat(store.getSidoCode()).isEqualTo("12");
                            assertThat(store.getAddress()).isEqualTo("전남 여수시 국동");
                        });
    }

    @Test
    @DisplayName("있어야 할 칸이 없으면 실패로 끝내고 앞에 받은 상품을 그대로 둔다")
    void changedFormatFails() {
        // given
        SOURCE_API.respond(PRODUCTS, response(PRODUCT.formatted("카레여왕(108g)")));
        collect(FetchSource.CHAMGAGYEOK_GOOD);
        SOURCE_API.respond(PRODUCTS, response("<item><id>1100</id><goodName>카레</goodName></item>"));

        // when
        SourceFetch sourceFetch = collect(FetchSource.CHAMGAGYEOK_GOOD);

        // then
        assertThat(sourceFetch.getStatus()).isEqualTo(FetchStatus.FAILED);
        assertThat(sourceFetch.getError()).contains("goodId");
        assertThat(dslContext.fetchValue(CHAMGAGYEOK_GOOD.NAME)).isEqualTo("카레여왕(108g)");
    }

    @Test
    @DisplayName("빈 목록이나 서버 오류도 실패로 남고, 다음 수집을 막지 않는다")
    void emptyListAndServerErrorFail() {
        // given
        SOURCE_API.respond(PRODUCTS, response(""));
        SOURCE_API.respond(STORES, query -> new StubbedResponse(500, ""));

        // when
        SourceFetch emptyFetch = collect(FetchSource.CHAMGAGYEOK_GOOD);
        SourceFetch errorFetch = collect(FetchSource.CHAMGAGYEOK_STORE);
        SOURCE_API.respond(PRODUCTS, response(PRODUCT.formatted("카레여왕(108g)")));
        SourceFetch nextFetch = collect(FetchSource.CHAMGAGYEOK_GOOD);

        // then
        assertThat(emptyFetch.getError()).contains("하나도 보내지 않았어요");
        assertThat(errorFetch.getError()).contains("HTTP 500");
        assertThat(nextFetch.getStatus()).isEqualTo(FetchStatus.SUCCEEDED);
    }

    @Test
    @DisplayName("같은 출처를 수집하는 중이면 409다")
    void runningSourceIsConflict() {
        // given
        sourceFetchService.start(FetchSource.CHAMGAGYEOK_GOOD, FetchParams.none());

        // when, then
        assertThatThrownBy(() -> collect(FetchSource.CHAMGAGYEOK_GOOD))
                .isInstanceOf(ApiException.class)
                .hasMessageContaining("이미 수집하고 있어요");
        assertThat(sourceFetchRepository.count()).isOne();
    }

    private SourceFetch collect(FetchSource source) {
        return sourceFetchRepository
                .findById(collectionService.collect(source, FetchParams.none()))
                .orElseThrow();
    }

    private static String response(String records) {
        return "<?xml version=\"1.0\" encoding=\"UTF-8\"?><response><result>" + records
                + "</result><resultCode>00</resultCode><resultMsg>ok</resultMsg></response>";
    }
}
