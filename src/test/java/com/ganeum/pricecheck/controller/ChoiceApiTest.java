package com.ganeum.pricecheck.controller;

import static com.ganeum.catalog.ReferenceFixture.saveItemRange;
import static com.ganeum.catalog.ReferenceFixture.saveStoreReference;
import static com.ganeum.global.jooq.Tables.CHOICE_TOKEN;
import static com.ganeum.global.jooq.Tables.ITEM_REFERENCE;
import static com.ganeum.global.jooq.Tables.PRICE_CHECK;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.startsWith;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.catalog.ProductSource;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.RepeatedTest;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.ResultActions;

@DisplayName("되묻기에 답하기 API")
class ChoiceApiTest extends PriceCheckApiTestSupport {

    static final String CHOICES = PRICE_CHECKS + "/choices";

    static final String RAMEN_WITHOUT_PRODUCT = """
            {"itemId": %d, "size": {"amount": 5, "unit": "EA"}, "quantity": 2, "price": 8900, "priceLabel": "SALE"}
            """.formatted(RAMEN);

    @BeforeEach
    void saveRamenPrices() {
        saveStoreReference(dslContext, SHIN_RAMEN, today.minusDays(27), 4450, "890", 316);
        saveItemRange(dslContext, RAMEN, ProductSource.CHAMGAGYEOK, today.minusDays(27), "790", "1160");
    }

    @Test
    @DisplayName("참고 판정에서 받은 토큰으로 상품을 고르면, 처음 입력한 값으로 정식 판정한다")
    void judgesChosenProduct() throws Exception {
        // given
        String choiceToken = receiveToken(memberToken, RAMEN_WITHOUT_PRODUCT);

        // when
        ResultActions response = answer(memberToken, choose(choiceToken, SHIN_RAMEN));

        // then
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("JUDGED"))
                .andExpect(jsonPath("$.data.product.id").value(SHIN_RAMEN))
                .andExpect(jsonPath("$.data.input.price").value(8900))
                .andExpect(jsonPath("$.data.input.priceLabel").value("SALE"))
                .andExpect(jsonPath("$.data.input.quantity").value(2))
                .andExpect(jsonPath("$.data.unit.userUnitPrice").value(890))
                .andExpect(jsonPath("$.data.judgments[0].verdict").value("NORMAL"))
                .andExpect(jsonPath("$.data.choiceToken").doesNotExist());
    }

    @Test
    @DisplayName("상품을 골라 판정하면 앞의 참고 판정만 지우고, 따로 한 참고 판정은 남긴다")
    void replacesReferenceCheck() throws Exception {
        // given
        ResultActions otherReference = check(memberToken, RAMEN_WITHOUT_PRODUCT);
        String choiceToken = receiveToken(memberToken, RAMEN_WITHOUT_PRODUCT);

        // when
        ResultActions response = answer(memberToken, choose(choiceToken, SHIN_RAMEN));

        // then
        response.andExpect(status().isOk());
        assertThat(findSavedIds()).containsExactlyInAnyOrder(readId(otherReference), readId(response));
    }

    @Test
    @DisplayName("고른 상품에 기준가가 없어 다시 참고 판정을 해도 앞의 참고 판정을 지운다")
    void replacesReferenceCheckWithAnotherReference() throws Exception {
        // given
        String choiceToken = receiveToken(memberToken, RAMEN_WITHOUT_PRODUCT);

        // when
        ResultActions response = answer(memberToken, choose(choiceToken, NEOGURI));

        // then
        response.andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("JUDGED_REFERENCE"));
        assertThat(findSavedIds()).containsExactly(readId(response));
    }

    @Test
    @DisplayName("고른 답으로 판정할 근거가 없어졌으면 앞의 참고 판정을 남긴다")
    void keepsReferenceCheckWithoutNewJudgment() throws Exception {
        // given
        ResultActions reference = check(memberToken, RAMEN_WITHOUT_PRODUCT);
        String choiceToken = read(reference, "$.data.choiceToken");
        dslContext.deleteFrom(ITEM_REFERENCE).execute();

        // when
        ResultActions response = answer(memberToken, choose(choiceToken, NEOGURI));

        // then
        response.andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("NOT_FOUND"));
        assertThat(findSavedIds()).containsExactly(readId(reference));
    }

    @Test
    @DisplayName("토큰은 해시만 저장하고, 저장한 판정에도 남기지 않는다")
    void neverStoresRawToken() throws Exception {
        // when
        String choiceToken = receiveToken(memberToken, RAMEN_WITHOUT_PRODUCT);

        // then
        assertThat(choiceToken).startsWith("ct_");
        assertThat(dslContext.selectFrom(CHOICE_TOKEN).fetch().formatJSON()).doesNotContain(choiceToken);
        assertThat(dslContext.fetchSingle(PRICE_CHECK).getResult().data()).doesNotContain("choiceToken");
    }

    @Test
    @DisplayName("한 번 쓴 토큰, 10분이 지난 토큰, 남의 토큰, 없는 토큰은 409다")
    void rejectsUnusableToken() throws Exception {
        // given
        String usedToken = receiveToken(memberToken, RAMEN_WITHOUT_PRODUCT);
        answer(memberToken, choose(usedToken, SHIN_RAMEN)).andExpect(status().isOk());
        String expiredToken = receiveToken(memberToken, RAMEN_WITHOUT_PRODUCT);
        dslContext
                .update(CHOICE_TOKEN)
                .set(CHOICE_TOKEN.EXPIRES_AT, LocalDateTime.now(ZoneOffset.UTC).minusSeconds(1))
                .execute();
        String tokenOfOtherMember =
                receiveToken(accessTokenService.issueAccessToken(OTHER_MEMBER_ID), RAMEN_WITHOUT_PRODUCT);

        // when, then
        for (String choiceToken : List.of(usedToken, expiredToken, tokenOfOtherMember, "ct_unknown")) {
            answer(memberToken, choose(choiceToken, SHIN_RAMEN))
                    .andExpect(status().isConflict())
                    .andExpect(jsonPath("$.code").value("ERR_CHOICE_EXPIRED"));
        }
    }

    @RepeatedTest(3)
    @DisplayName("같은 토큰으로 동시에 답해도 한 번만 판정한다")
    void simultaneousAnswersPassOnce() throws Exception {
        // given
        String choiceToken = receiveToken(memberToken, RAMEN_WITHOUT_PRODUCT);

        // when
        List<MockHttpServletResponse> responses =
                sendAtTheSameTime(5, () -> answer(memberToken, choose(choiceToken, SHIN_RAMEN)));

        // then
        assertThat(responses)
                .extracting(MockHttpServletResponse::getStatus)
                .containsExactlyInAnyOrder(200, 409, 409, 409, 409);
        assertThat(dslContext.fetchCount(PRICE_CHECK, PRICE_CHECK.PRODUCT_ID.eq(SHIN_RAMEN)))
                .isEqualTo(1);
    }

    @Test
    @DisplayName("잘못 고른 답은 400이고, 토큰은 그대로 남아 다시 답할 수 있다")
    void wrongAnswerKeepsToken() throws Exception {
        // given
        String choiceToken = receiveToken(memberToken, RAMEN_WITHOUT_PRODUCT);

        // when, then: 우유는 라면의 상품이 아니다
        answer(memberToken, choose(choiceToken, MAEIL_MILK))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.errors[0].field").value("optionId"));
        assertThat(findSavedIds()).hasSize(1);

        // when, then
        answer(memberToken, choose(choiceToken, SHIN_RAMEN)).andExpect(status().isOk());
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', textBlock = """
            "optionId": "신라면"
            "optionId": "9999999999999999999999"
            "optionId": "79", "notListed": true
            "notListed": false
            """)
    @DisplayName("상품과 목록에 없어요 가운데 하나만, 올바른 번호로 보내야 한다")
    void invalidAnswer(String answerFields) throws Exception {
        // given
        String choiceToken = receiveToken(memberToken, RAMEN_WITHOUT_PRODUCT);

        // when, then
        answer(memberToken, "{\"choiceToken\": \"%s\", %s}".formatted(choiceToken, answerFields))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ERR_VALIDATION"));
    }

    @Test
    @DisplayName("목록에 없다고 적은 이름이 이미 있는 상품과 비슷하면, 저장하지 않고 그 상품인지 묻는다")
    void asksWhenNameIsSimilar() throws Exception {
        // when: 「진라면」은 순한맛과 매운맛이 있다
        ResultActions response = check(memberToken, unlisted("진라면"));

        // then
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("NEEDS_CHOICE"))
                .andExpect(jsonPath("$.data.id").doesNotExist())
                .andExpect(jsonPath("$.data.question.reason").value("AMBIGUOUS_PRODUCT"))
                .andExpect(jsonPath("$.data.question.options[*].id", contains("83", "84")))
                .andExpect(jsonPath("$.data.question.options[0].label").value("진라면 매운맛(5개입)"))
                .andExpect(jsonPath("$.data.question.options[0].detail").value("5개"))
                .andExpect(jsonPath("$.data.choiceToken").value(startsWith("ct_")));
        assertThat(dslContext.fetchCount(PRICE_CHECK)).isZero();
    }

    @Test
    @DisplayName("제조사나 개수를 덧붙여 적은 이름도 비슷한 상품을 찾고, 관계없는 이름은 묻지 않는다")
    void findsSimilarProductByLongerName() throws Exception {
        // when, then
        check(memberToken, unlisted("농심 신라면 5개입")).andExpect(jsonPath("$.data.question.options[*].id", contains("79")));
        check(memberToken, unlisted("불닭볶음면"))
                .andExpect(jsonPath("$.data.status").value("JUDGED_REFERENCE"))
                .andExpect(jsonPath("$.data.choiceToken").doesNotExist());
        check(memberToken, unlisted("%%")).andExpect(jsonPath("$.data.status").value("JUDGED_REFERENCE"));
    }

    @Test
    @DisplayName("참고 판정을 받고 이름 없이 목록에 없다고만 답해도 참고 판정을 저장한다")
    void unlistedWithoutName() throws Exception {
        // given
        String choiceToken = receiveToken(memberToken, RAMEN_WITHOUT_PRODUCT);

        // when
        ResultActions response = answer(memberToken, """
                {"choiceToken": "%s", "notListed": true}
                """.formatted(choiceToken));

        // then
        response.andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("JUDGED_REFERENCE"));
        assertThat(dslContext.fetchSingle(PRICE_CHECK)).satisfies(saved -> {
            assertThat(saved.getNotListed()).isTrue();
            assertThat(saved.getRecordName()).isNull();
        });
    }

    @Test
    @DisplayName("긴 이름을 60자로 자를 때 마지막 글자가 이모지여도 깨지지 않는다")
    void cutsNameByCharacter() throws Exception {
        // given: ㎏은 kg 두 글자로 풀려서, 이모지가 60번째 글자가 된다
        String productName = "㎏".repeat(10) + "가".repeat(39) + "🍜";

        // when
        ResultActions response = check(memberToken, unlisted(productName + "면"));

        // then
        response.andExpect(status().isOk());
        assertThat(dslContext.fetchSingle(PRICE_CHECK).getRecordName()).endsWith("가🍜");
    }

    @Test
    @DisplayName("비슷한 상품이 아니라고 답하면 처음 적은 이름으로 참고 판정을 저장하고 다시 묻지 않는다")
    void keepsUnlistedNameAfterQuestion() throws Exception {
        // given
        String choiceToken = receiveToken(memberToken, unlisted("진라면"));

        // when
        ResultActions response = answer(memberToken, """
                {"choiceToken": "%s", "notListed": true}
                """.formatted(choiceToken));

        // then
        response.andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("JUDGED_REFERENCE"));
        assertThat(dslContext.fetchSingle(PRICE_CHECK)).satisfies(saved -> {
            assertThat(saved.getNotListed()).isTrue();
            assertThat(saved.getRecordName()).isEqualTo("진라면");
        });
    }

    private List<Long> findSavedIds() {
        return dslContext.select(PRICE_CHECK.ID).from(PRICE_CHECK).fetch(PRICE_CHECK.ID);
    }

    private static long readId(ResultActions response) throws Exception {
        return PriceCheckApiTestSupport.<Number>read(response, "$.data.id").longValue();
    }

    private String receiveToken(String token, String requestBody) throws Exception {
        return read(check(token, requestBody).andExpect(status().isOk()), "$.data.choiceToken");
    }

    private ResultActions answer(String token, String requestBody) throws Exception {
        return send(token, post(CHOICES).contentType(MediaType.APPLICATION_JSON).content(requestBody));
    }

    private static String choose(String choiceToken, long productId) {
        return """
                {"choiceToken": "%s", "optionId": "%d"}
                """.formatted(choiceToken, productId);
    }

    private static String unlisted(String productName) {
        return """
                {"itemId": %d, "notListed": true, "productName": "%s", "size": {"amount": 5, "unit": "EA"}, "price": 4900}
                """.formatted(RAMEN, productName);
    }
}
