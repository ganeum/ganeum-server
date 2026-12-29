package com.ganeum.source.service.kosis;

import static com.ganeum.global.jooq.Tables.ITEM_SOURCE_CODE;
import static com.ganeum.global.jooq.Tables.KOSIS_INDEX;
import static org.assertj.core.api.Assertions.assertThat;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.entity.FetchStatus;
import com.ganeum.source.entity.SourceFetch;
import com.ganeum.source.repository.command.SourceFetchRepository;
import com.ganeum.source.repository.query.KosisIndexQueryRepository;
import com.ganeum.source.service.CollectionService;
import com.ganeum.source.service.FetchParams;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

@DisplayName("KOSIS 품목별 물가지수 수집")
class KosisIndexCollectTest extends IntegrationTestSupport {

    static final String INDEXES = "/kosis/Param/statisticsParameterData.do";
    static final String TABLE_ID = "DT_1M25112";
    static final String RAMEN_CODE = "B01A01109";
    static final String GLASS_NOODLE_CODE = "B01A01110";

    @Autowired
    CollectionService collectionService;

    @Autowired
    SourceFetchRepository sourceFetchRepository;

    @Autowired
    KosisIndexQueryRepository kosisIndexQueryRepository;

    @Test
    @DisplayName("기간의 지수를 저장하고, 다시 받으면 새로 나온 달만 더한다")
    void savesNewMonths() {
        // given
        SOURCE_API.respond(INDEXES, "[" + index(RAMEN_CODE, "라면", "202610", "103.58") + "]");

        // when: 10월 지수까지 나왔을 때 받는다
        SourceFetch firstFetch = collect();

        // then
        assertThat(firstFetch.getRowCount()).isOne();
        assertThat(SOURCE_API.receivedRequests().getFirst().query())
                .containsEntry("tblId", TABLE_ID)
                .containsEntry("startPrdDe", "202501")
                .containsEntry("endPrdDe", "202611");
        assertThat(dslContext.fetchSingle(KOSIS_INDEX)).satisfies(index -> {
            assertThat(index.getItemName()).isEqualTo("라면");
            assertThat(index.getMonth()).isEqualTo(LocalDate.of(2026, 10, 1));
            assertThat(index.getValue()).isEqualByComparingTo("103.58");
        });

        // when: 11월 지수가 나온 뒤 다시 받는다
        SOURCE_API.respond(
                INDEXES,
                "[" + index(RAMEN_CODE, "라면", "202610", "103.58") + "," + index(RAMEN_CODE, "라면", "202611", "85.837")
                        + "]");
        SourceFetch secondFetch = collect();

        // then
        assertThat(secondFetch.getRowCount()).isOne();
        assertThat(secondFetch.getSkippedCount()).isOne();
    }

    @Test
    @DisplayName("KOSIS가 오류로 답하면 실패로 끝내고 이유를 남긴다")
    void errorResponseFails() {
        // given
        SOURCE_API.respond(INDEXES, "{\"err\":\"21\",\"errMsg\":\"해당 통계표가 존재하지 않습니다.\"}");

        // when
        SourceFetch sourceFetch = collect();

        // then
        assertThat(sourceFetch.getStatus()).isEqualTo(FetchStatus.FAILED);
        assertThat(sourceFetch.getError()).contains("코드 21", "통계표가 존재하지 않습니다");
    }

    @Test
    @DisplayName("카탈로그의 품목 코드가 다른 품목을 가리키면 찾아낸다")
    void findsCodeThatMeansAnotherItem() {
        // given: 옛 통계표에서 라면이던 코드가 새 통계표에서는 당면이다
        saveSourceCode(115L, GLASS_NOODLE_CODE, "라면");
        saveSourceCode(136L, "B01A01502", "식용유");
        SOURCE_API.respond(
                INDEXES,
                "[" + index(GLASS_NOODLE_CODE, "당면", "202610", "108.01") + ","
                        + index("B01A01502", "식용유", "202610", "99.10") + "]");
        collect();

        // when, then
        assertThat(kosisIndexQueryRepository.findCodesWithoutSameName(TABLE_ID)).containsExactly(GLASS_NOODLE_CODE);
    }

    private SourceFetch collect() {
        long fetchId = collectionService.collect(
                FetchSource.KOSIS_INDEX, FetchParams.ofDates(LocalDate.of(2025, 1, 1), LocalDate.of(2026, 11, 1)));
        return sourceFetchRepository.findById(fetchId).orElseThrow();
    }

    private void saveSourceCode(long itemId, String code, String kosisName) {
        dslContext
                .insertInto(ITEM_SOURCE_CODE)
                .set(ITEM_SOURCE_CODE.ITEM_ID, itemId)
                .set(ITEM_SOURCE_CODE.SOURCE, "KOSIS")
                .set(ITEM_SOURCE_CODE.CODE, code)
                .set(ITEM_SOURCE_CODE.NOTE, kosisName)
                .execute();
    }

    private static String index(String itemCode, String itemName, String month, String value) {
        return """
                {"TBL_ID":"DT_1M25112","C1":"T10","C1_NM":"전국","C2":"%s","C2_NM":"%s","PRD_DE":"%s","DT":"%s"}
                """.formatted(itemCode, itemName, month, value);
    }
}
