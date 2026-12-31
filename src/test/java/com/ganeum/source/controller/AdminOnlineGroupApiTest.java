package com.ganeum.source.controller;

import static com.ganeum.global.jooq.Tables.ITEM_SOURCE_CODE;
import static com.ganeum.global.jooq.Tables.ONLINE_GROUP;
import static com.ganeum.global.jooq.Tables.ONLINE_LISTING;
import static com.ganeum.global.jooq.Tables.PRODUCT;
import static com.ganeum.global.jooq.Tables.PRODUCT_REFERENCE;
import static com.ganeum.global.jooq.Tables.PRODUCT_SOURCE_CODE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.hasItem;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.account.MemberFixture;
import com.ganeum.account.service.AccessTokenService;
import com.ganeum.catalog.CatalogFixture;
import com.ganeum.source.repository.bulk.OnlinePriceBulkRepository;
import com.ganeum.source.repository.bulk.OnlinePriceBulkRepository.ListingPrice;
import com.ganeum.source.service.online.OnlineGroupService;
import com.jayway.jsonpath.JsonPath;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.Collectors;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

@DisplayName("온라인 상품 연결 API")
class AdminOnlineGroupApiTest extends IntegrationTestSupport {

    static final String GROUPS = "/api/v1/admin/online-groups";
    static final String LINKED_GROUPS = GROUPS + "/linked";
    static final String APPROVE = GROUPS + "/approve";
    static final LocalDate PRICE_DATE = LocalDate.of(2026, 12, 18);
    static final String RAMEN_CODE = "A01110";
    static final long RAMEN = 115L;
    static final long SHIN_RAMEN_PRODUCT = 79L;
    static final long EGG_PRODUCT = 584L;
    static final long MEMBER_ID = 7L;

    @Autowired
    AccessTokenService accessTokenService;

    @Autowired
    OnlineGroupService onlineGroupService;

    @Autowired
    OnlinePriceBulkRepository onlinePriceBulkRepository;

    @BeforeEach
    void setUpCatalogAndGroups() {
        CatalogFixture.load(dslContext);
        MemberFixture.save(dslContext, ADMIN_ID);
        dslContext
                .insertInto(ITEM_SOURCE_CODE)
                .set(ITEM_SOURCE_CODE.ITEM_ID, RAMEN)
                .set(ITEM_SOURCE_CODE.SOURCE, "ONLINE")
                .set(ITEM_SOURCE_CODE.CODE, RAMEN_CODE)
                .execute();
        saveListings(100, 6, "【%s】 장인 라면 120g %d개");
        saveListings(200, 5, "【%s】 라면 110g %d개");
        saveListings(300, 4, "【%s】 건면 라면 100g %d개");
        onlineGroupService.groupListings();
    }

    @Test
    @DisplayName("판매글이 5개 이상인 묶음만 많은 순서로 나오고, cursor로 이어서 읽는다")
    void listsGroupsWithMoreListingsFirst() throws Exception {
        // when: 하나만 읽는다
        ResultActions firstPage = send(get(GROUPS).param("limit", "1"));

        // then
        firstPage
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalCount").value(2))
                .andExpect(jsonPath("$.data.items[0].name").value("장인 라면"))
                .andExpect(jsonPath("$.data.items[0].size").value("120g"))
                .andExpect(jsonPath("$.data.items[0].itemId").value(RAMEN))
                .andExpect(jsonPath("$.data.items[0].listingCount").value(6))
                .andExpect(jsonPath("$.data.items[0].checkCount").isEmpty());

        // when: 받은 cursor로 다음 페이지를 읽는다
        ResultActions secondPage = send(get(GROUPS).param("cursor", read(firstPage, "$.data.nextCursor")));

        // then
        secondPage
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].name").value("라면"))
                .andExpect(jsonPath("$.data.nextCursor").isEmpty());
    }

    @Test
    @DisplayName("묶음을 열면 이유, 판매글의 묶음 수와 최근 가격, 연결할 수 있는 상품이 나온다")
    void showsGroupDetails() throws Exception {
        // given
        long listingId = listingIds("장인 라면").getFirst();
        ListingPrice nextDayPrice = new ListingPrice(100, "【가】 장인 라면 120g 1개", 1300, 1300, List.of(RAMEN_CODE));
        onlinePriceBulkRepository.addPrices(1L, PRICE_DATE.plusDays(1), List.of(nextDayPrice));

        // when
        ResultActions response = send(get(GROUPS + "/" + groupId("장인 라면")));

        // then
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.data.packCount").value(1))
                .andExpect(jsonPath("$.data.reason").value("이름에 아는 브랜드가 없어서 어느 상품인지 확인해야 해요."))
                .andExpect(jsonPath("$.data.listings.length()").value(6))
                .andExpect(jsonPath("$.data.listings[0].id").value(String.valueOf(listingId)))
                .andExpect(jsonPath("$.data.listings[0].price").value(1300))
                .andExpect(jsonPath("$.data.listings[1].packCount").value(2))
                .andExpect(jsonPath("$.data.listings[1].included").value(true))
                .andExpect(jsonPath("$.data.products[?(@.id == 79)].name").value("신라면(5개입)"));
    }

    @Test
    @DisplayName("다른 상품은 빼고 묶음 수를 고쳐서 새 상품으로 등록한다")
    void registersNewProduct() throws Exception {
        // given: 첫 판매글은 빼고, 두 번째 판매글의 묶음 수를 20개로 고친다
        long groupId = groupId("장인 라면");
        List<Long> listingIds = listingIds("장인 라면");
        List<String> choices = choicesOf(listingIds);
        choices.set(0, choice(listingIds.get(0), 1, false));
        choices.set(1, choice(listingIds.get(1), 20, true));

        // when
        ResultActions response = link(groupId, null, choices);

        // then
        response.andExpect(status().isNoContent());
        assertThat(dslContext.fetchSingle(PRODUCT, PRODUCT.ORIGIN.eq("ONLINE"))).satisfies(product -> {
            assertThat(product.getName()).isEqualTo("장인 라면");
            assertThat(product.getSpecLabel()).isEqualTo("120g");
            assertThat(linkedProductIds(groupId)).containsExactly(product.getId());
        });
        assertThat(dslContext.fetchSingle(ONLINE_GROUP, ONLINE_GROUP.ID.eq(groupId)))
                .satisfies(group -> {
                    assertThat(group.getStatus()).isEqualTo("LINKED");
                    assertThat(group.getListingCount()).isEqualTo(5);
                });
        assertThat(dslContext.fetchSingle(ONLINE_LISTING, ONLINE_LISTING.ID.eq(listingIds.get(0))))
                .satisfies(listing -> assertThat(listing.getExcludedReason()).isEqualTo("REMOVED"));
        assertThat(dslContext.fetchSingle(ONLINE_LISTING, ONLINE_LISTING.ID.eq(listingIds.get(1))))
                .satisfies(listing -> assertThat(listing.getParsedPack()).isEqualTo(20));
        send(get(GROUPS + "/" + groupId)).andExpect(status().isNotFound());
    }

    @Test
    @DisplayName("이미 있는 상품에 연결하고, 취소하면 연결을 끊고 확인할 목록으로 되돌린다")
    void linksToExistingProductAndReopens() throws Exception {
        // given
        long groupId = groupId("장인 라면");

        // when: 신라면(5개입)에 연결한다
        ResultActions linkResponse = link(groupId, SHIN_RAMEN_PRODUCT, choicesOf(listingIds("장인 라면")));

        // then
        linkResponse.andExpect(status().isNoContent());
        assertThat(linkedProductIds(groupId)).containsExactly(SHIN_RAMEN_PRODUCT);

        // when: 연결을 취소한다
        ResultActions reopenResponse = send(post(GROUPS + "/" + groupId + "/reopen"));

        // then
        reopenResponse.andExpect(status().isNoContent());
        assertThat(linkedProductIds(groupId)).isEmpty();
        assertThat(dslContext
                        .fetchSingle(PRODUCT, PRODUCT.ID.eq(SHIN_RAMEN_PRODUCT))
                        .getRetired())
                .isFalse();
        send(get(GROUPS + "/" + groupId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.reason").value("관리자가 연결을 취소했어요."));
    }

    @Test
    @DisplayName("새 상품 등록을 취소하면 상품을 중지하고, 다시 등록하면 같은 번호를 쓴다. 취소한 묶음은 배치가 승인할 목록에 다시 올리지 않는다")
    void reopeningRetiresNewProduct() throws Exception {
        // given
        long groupId = groupId("장인 라면");
        List<String> choices = choicesOf(listingIds("장인 라면"));
        link(groupId, null, choices);
        long productId = linkedProductIds(groupId).getFirst();

        // when: 등록을 취소한 뒤 판매글이 늘었다
        send(post(GROUPS + "/" + groupId + "/reopen"));
        saveListing(900, "장인 라면 120g 30개");
        onlineGroupService.groupListings();

        // then
        assertThat(dslContext.fetchSingle(PRODUCT, PRODUCT.ID.eq(productId)).getRetired())
                .isTrue();
        assertThat(linkedProductIds(groupId)).isEmpty();
        send(get(GROUPS + "/" + groupId)).andExpect(jsonPath("$.data.reason").value("관리자가 연결을 취소했어요."));

        // when: 다시 등록한다
        link(groupId, null, choicesOf(listingIds("장인 라면"))).andExpect(status().isNoContent());

        // then
        assertThat(linkedProductIds(groupId)).containsExactly(productId);
        assertThat(dslContext.fetchSingle(PRODUCT, PRODUCT.ID.eq(productId)).getRetired())
                .isFalse();
    }

    @Test
    @DisplayName("다른 묶음도 연결한 상품은 처음 만든 묶음을 되돌려도 중지하지 않고, 판매글을 빼서 5개보다 적어진 묶음도 목록에 돌아온다")
    void reopeningKeepsSharedProduct() throws Exception {
        // given: 두 묶음을 한 상품에 연결하면서 앞의 묶음은 판매글을 두 개만 골랐다
        long firstGroupId = groupId("장인 라면");
        List<Long> listingIds = listingIds("장인 라면");
        List<String> choices = new ArrayList<>();
        for (int index = 0; index < listingIds.size(); index++) {
            choices.add(choice(listingIds.get(index), 1, index < 2));
        }
        link(firstGroupId, null, choices).andExpect(status().isNoContent());
        long productId = linkedProductIds(firstGroupId).getFirst();
        long secondGroupId = groupId("라면");
        link(secondGroupId, productId, choicesOf(listingIds("라면"))).andExpect(status().isNoContent());

        // when
        send(post(GROUPS + "/" + firstGroupId + "/reopen")).andExpect(status().isNoContent());

        // then
        assertThat(dslContext.fetchSingle(PRODUCT, PRODUCT.ID.eq(productId)).getRetired())
                .isFalse();
        assertThat(linkedProductIds(secondGroupId)).containsExactly(productId);
        send(get(GROUPS))
                .andExpect(jsonPath("$.data.totalCount").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value(String.valueOf(firstGroupId)))
                .andExpect(jsonPath("$.data.items[0].listingCount").value(2));
    }

    @Test
    @DisplayName("승인할 묶음만 골라 보고 한꺼번에 승인하면, 새 상품으로 등록되고 목록에서 빠진다")
    void approvesClearGroups() throws Exception {
        // given
        long groupId = saveClearGroup();
        for (int packCount = 1; packCount <= 5; packCount++) {
            saveListing(500 + packCount, "농심 도전 라면 140g %d개".formatted(packCount), 1300 * packCount);
        }
        onlineGroupService.groupListings();
        long otherGroupId = groupId("농심 도전 라면");

        // when: 승인할 목록과 따로 확인할 목록을 나눠 읽는다
        ResultActions approvableList = send(get(GROUPS).param("approvable", "true"));
        ResultActions unclearList = send(get(GROUPS).param("approvable", "false"));

        // then
        approvableList
                .andExpect(jsonPath("$.data.totalCount").value(2))
                .andExpect(jsonPath("$.data.items[0].name").value("오뚜기 도전 라면"))
                .andExpect(jsonPath("$.data.items[1].name").value("농심 도전 라면"));
        unclearList
                .andExpect(jsonPath("$.data.totalCount").value(2))
                .andExpect(jsonPath("$.data.items[0].name").value("장인 라면"))
                .andExpect(jsonPath("$.data.items[1].name").value("라면"));
        assertThat(dslContext.fetchCount(PRODUCT, PRODUCT.ORIGIN.eq("ONLINE"))).isZero();

        // when: 둘 다 승인한다
        ResultActions response = approve(groupId, otherGroupId);

        // then
        response.andExpect(status().isNoContent());
        assertThat(dslContext.fetchSingle(
                        PRODUCT, PRODUCT.ID.eq(linkedProductIds(groupId).getFirst())))
                .satisfies(product -> {
                    assertThat(product.getName()).isEqualTo("오뚜기 도전 라면");
                    assertThat(product.getSpecLabel()).isEqualTo("130g");
                    assertThat(product.getRetired()).isFalse();
                });
        assertThat(linkedProductIds(otherGroupId)).hasSize(1);
        send(get(GROUPS).param("approvable", "true"))
                .andExpect(jsonPath("$.data.totalCount").value(0));
        send(get(LINKED_GROUPS)).andExpect(jsonPath("$.data.totalCount").value(2));
    }

    @Test
    @DisplayName("승인할 수 없는 묶음이 하나라도 섞여 있으면 409이고 아무것도 등록하지 않는다")
    void approvesAllOrNothing() throws Exception {
        // given
        long clearGroupId = saveClearGroup();

        // when, then
        approve(clearGroupId, groupId("장인 라면"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("목록을 연 뒤에 바뀐 상품이 있어요. 다시 확인해 주세요."));
        assertThat(dslContext.fetchCount(PRODUCT, PRODUCT.ORIGIN.eq("ONLINE"))).isZero();

        // when: 두 관리자가 같은 묶음을 동시에 승인한다
        List<MockHttpServletResponse> responses = sendAtTheSameTime(2, () -> approve(clearGroupId));

        // then
        assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsExactlyInAnyOrder(204, 409);
        assertThat(dslContext.fetchCount(PRODUCT, PRODUCT.ORIGIN.eq("ONLINE"))).isOne();
    }

    @Test
    @DisplayName("배치가 쓰고 있는 묶음을 승인하면 기다리지 않고 409로 답한다")
    void approvingDoesNotWaitForBatch() throws Exception {
        // given
        long groupId = saveClearGroup();

        // when: 배치의 트랜잭션이 묶음을 잠그고 있는 동안 승인한다
        List<MockHttpServletResponse> responses = dslContext.transactionResult(batch -> {
            batch.dsl()
                    .selectFrom(ONLINE_GROUP)
                    .where(ONLINE_GROUP.ID.eq(groupId))
                    .forUpdate()
                    .fetch();
            return sendAtTheSameTime(1, () -> approve(groupId));
        });

        // then
        assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsExactly(409);
        approve(groupId).andExpect(status().isNoContent());
    }

    @Test
    @DisplayName("승인할 묶음을 하나도 고르지 않으면 400이다")
    void rejectsEmptyApproval() throws Exception {
        // when
        ResultActions response = approve();

        // then
        response.andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("상품에 연결한 묶음만 최근에 연결한 순서로 나오고, cursor로 이어서 읽는다")
    void listsLinkedGroupsFromLatest() throws Exception {
        // given: 관리자가 묶음 하나를 승인하고, 다른 묶음을 신라면(5개입)에 연결했다
        approveClearGroup();
        link(groupId("장인 라면"), SHIN_RAMEN_PRODUCT, choicesOf(listingIds("장인 라면")))
                .andExpect(status().isNoContent());

        // when: 하나만 읽는다
        ResultActions firstPage = send(get(LINKED_GROUPS).param("limit", "1"));

        // then
        firstPage
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.totalCount").value(2))
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].id").value(String.valueOf(groupId("장인 라면"))))
                .andExpect(jsonPath("$.data.items[0].size").value("120g"))
                .andExpect(jsonPath("$.data.items[0].itemId").value(RAMEN))
                .andExpect(jsonPath("$.data.items[0].listingCount").value(6))
                .andExpect(jsonPath("$.data.items[0].product.id").value(SHIN_RAMEN_PRODUCT))
                .andExpect(jsonPath("$.data.items[0].product.name").value("신라면(5개입)"));

        // when: 받은 cursor로 다음 페이지를 읽는다
        ResultActions secondPage = send(get(LINKED_GROUPS).param("cursor", read(firstPage, "$.data.nextCursor")));

        // then
        secondPage
                .andExpect(jsonPath("$.data.items.length()").value(1))
                .andExpect(jsonPath("$.data.items[0].name").value("오뚜기 도전 라면"))
                .andExpect(jsonPath("$.data.items[0].product.name").value("오뚜기 도전 라면"))
                .andExpect(jsonPath("$.data.nextCursor").isEmpty());
    }

    @Test
    @DisplayName("연결한 묶음을 판매글 묶음의 이름이나 상품의 이름으로 찾고, %와 _는 글자 그대로 찾는다")
    void searchesLinkedGroupsByName() throws Exception {
        // given
        approveClearGroup();
        link(groupId("장인 라면"), SHIN_RAMEN_PRODUCT, choicesOf(listingIds("장인 라면")))
                .andExpect(status().isNoContent());

        // when
        ResultActions byGroupName = send(get(LINKED_GROUPS).param("q", " 장인 "));
        ResultActions byProductName = send(get(LINKED_GROUPS).param("q", "신라면"));
        ResultActions byPercent = send(get(LINKED_GROUPS).param("q", "%"));
        ResultActions byUnderscore = send(get(LINKED_GROUPS).param("q", "_"));

        // then
        byGroupName
                .andExpect(jsonPath("$.data.totalCount").value(1))
                .andExpect(jsonPath("$.data.items[0].name").value("장인 라면"));
        byProductName
                .andExpect(jsonPath("$.data.totalCount").value(1))
                .andExpect(jsonPath("$.data.items[0].name").value("장인 라면"));
        byPercent.andExpect(jsonPath("$.data.items").isEmpty());
        byUnderscore.andExpect(jsonPath("$.data.items").isEmpty());
    }

    @Test
    @DisplayName("승인한 묶음을 열어 판매글을 보고 되돌리면, 연결 목록에서 빠지고 확인할 목록으로 간다")
    void reopensApprovedGroup() throws Exception {
        // given
        long groupId = approveClearGroup();
        long productId = linkedProductIds(groupId).getFirst();

        // when: 연결한 묶음을 연다
        ResultActions detailResponse = send(get(LINKED_GROUPS + "/" + groupId));

        // then
        detailResponse
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("오뚜기 도전 라면"))
                .andExpect(jsonPath("$.data.product.id").value(productId))
                .andExpect(jsonPath("$.data.listings.length()").value(5))
                .andExpect(jsonPath("$.data.listings[0].price").value(1200))
                .andExpect(jsonPath("$.data.listings[1].packCount").value(2));

        // when: 연결을 취소한다
        send(post(GROUPS + "/" + groupId + "/reopen")).andExpect(status().isNoContent());

        // then
        send(get(LINKED_GROUPS)).andExpect(jsonPath("$.data.totalCount").value(0));
        send(get(LINKED_GROUPS + "/" + groupId)).andExpect(status().isNotFound());
        send(get(GROUPS + "/" + groupId)).andExpect(status().isOk());
        assertThat(dslContext.fetchSingle(PRODUCT, PRODUCT.ID.eq(productId)).getRetired())
                .isTrue();
    }

    @Test
    @DisplayName("등록하지 않기로 하면 목록에서 빠지고, 취소하면 돌아온다")
    void skipsAndReopens() throws Exception {
        // given
        long groupId = groupId("라면");

        // when: 등록하지 않기로 한다
        send(post(GROUPS + "/" + groupId + "/skip")).andExpect(status().isNoContent());

        // then
        send(get(GROUPS)).andExpect(jsonPath("$.data.totalCount").value(1));

        // when: 취소한다
        send(post(GROUPS + "/" + groupId + "/reopen")).andExpect(status().isNoContent());

        // then
        send(get(GROUPS)).andExpect(jsonPath("$.data.totalCount").value(2));
    }

    @Test
    @DisplayName("확인하는 동안 판매글이 바뀌었거나 이미 처리한 묶음이면 409이고 아무것도 바꾸지 않는다")
    void changedGroupIsConflict() throws Exception {
        // given: 화면을 연 뒤에 배치가 판매글을 더했다
        long groupId = groupId("장인 라면");
        List<String> choices = choicesOf(listingIds("장인 라면"));
        saveListing(900, "【가】 장인 라면 120g 30개");
        onlineGroupService.groupListings();

        // when
        ResultActions changedResponse = link(groupId, null, choices);

        // then
        changedResponse
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.detail").value("확인하는 동안 판매글이 바뀌었어요. 다시 확인해 주세요."));
        assertThat(linkedProductIds(groupId)).isEmpty();

        // when: 두 관리자가 같은 묶음을 동시에 등록한다
        List<String> newChoices = choicesOf(listingIds("장인 라면"));
        List<MockHttpServletResponse> responses = sendAtTheSameTime(2, () -> link(groupId, null, newChoices));

        // then
        assertThat(responses).extracting(MockHttpServletResponse::getStatus).containsExactlyInAnyOrder(204, 409);
        assertThat(dslContext.fetchCount(PRODUCT, PRODUCT.ORIGIN.eq("ONLINE"))).isOne();
    }

    @Test
    @DisplayName("고른 판매글이 없거나 묶음 수가 없거나 다른 품목의 상품이면 400이다")
    void rejectsInvalidLink() throws Exception {
        // given
        long groupId = groupId("장인 라면");
        List<Long> listingIds = listingIds("장인 라면");
        List<String> nothingIncluded =
                listingIds.stream().map(id -> choice(id, 1, false)).toList();
        List<String> packCountMissing =
                listingIds.stream().map(id -> choice(id, null, true)).toList();

        // when, then
        link(groupId, null, nothingIncluded).andExpect(status().isBadRequest());
        link(groupId, null, packCountMissing).andExpect(status().isBadRequest());
        link(groupId, null, List.of()).andExpect(status().isBadRequest());
        List<String> repeatedListing = choicesOf(listingIds);
        repeatedListing.add(choice(listingIds.getFirst(), null, false));
        link(groupId, null, repeatedListing).andExpect(status().isBadRequest());
        link(groupId, EGG_PRODUCT, choicesOf(listingIds)).andExpect(status().isBadRequest());
        assertThat(dslContext.fetchCount(ONLINE_GROUP, ONLINE_GROUP.STATUS.eq("LINKED")))
                .isZero();
    }

    @Test
    @DisplayName("한 개 용량이 없는 상품과 이름이 같은 묶음은 판매글이 하나여도 목록에 나오고, 묶음 수를 고쳐 연결하면 묶음 가격이 그대로 기준가가 된다")
    void linksGroupWithoutPieceSize() throws Exception {
        // given: 5개 묶음의 전체 무게만 적은 판매글이다
        saveListing(500, "신라면 600g", 5500);
        onlineGroupService.groupListings();

        // when
        ResultActions listResponse = send(get(GROUPS).param("approvable", "false"));

        // then
        listResponse.andExpect(status().isOk()).andExpect(jsonPath("$.data.items[*].name", hasItem("신라면")));

        // when: 묶음 수를 5로 고쳐서 신라면(5개입)에 연결한다
        ResultActions linkResponse = link(groupId("신라면"), SHIN_RAMEN_PRODUCT, choicesOf(listingIds("신라면")));

        // then
        linkResponse.andExpect(status().isNoContent());
        assertThat(onlinePrices()).containsExactly(5500);
    }

    @Test
    @DisplayName("승인하면 다음 수집을 기다리지 않고 기준가가 생기고, 되돌리면 없어진다")
    void referencesFollowLinks() throws Exception {
        // when: 승인한다
        long groupId = approveClearGroup();

        // then
        assertThat(onlinePrices()).containsExactly(1200);

        // when: 되돌린다
        ResultActions response = send(post(GROUPS + "/" + groupId + "/reopen"));

        // then
        response.andExpect(status().isNoContent());
        assertThat(onlinePrices()).isEmpty();
    }

    @ParameterizedTest
    @ValueSource(strings = {"", "/1", "/linked", "/linked/1"})
    @DisplayName("관리자가 아닌 회원은 403이다")
    void memberIsForbidden(String path) throws Exception {
        // given
        MemberFixture.save(dslContext, MEMBER_ID);

        // when
        ResultActions response = sendAs(MEMBER_ID, get(GROUPS + path));

        // then
        response.andExpect(status().isForbidden());
    }

    private long approveClearGroup() throws Exception {
        long groupId = saveClearGroup();
        approve(groupId).andExpect(status().isNoContent());
        return groupId;
    }

    private long saveClearGroup() {
        for (int packCount = 1; packCount <= 5; packCount++) {
            saveListing(400 + packCount, "오뚜기 도전 라면 130g %d개".formatted(packCount), 1200 * packCount);
        }
        onlineGroupService.groupListings();
        return groupId("오뚜기 도전 라면");
    }

    private void saveListings(long firstPi, int count, String nameFormat) {
        for (int index = 0; index < count; index++) {
            String brand = "가";
            if (index % 2 == 1) {
                brand = "나";
            }
            saveListing(firstPi + index, nameFormat.formatted(brand, index + 1));
        }
    }

    private void saveListing(long pi, String name) {
        saveListing(pi, name, 1200);
    }

    private void saveListing(long pi, String name, int price) {
        onlinePriceBulkRepository.addPrices(
                1L, PRICE_DATE, List.of(new ListingPrice(pi, name, price, price, List.of(RAMEN_CODE))));
    }

    private List<Integer> onlinePrices() {
        return dslContext
                .select(PRODUCT_REFERENCE.PRICE)
                .from(PRODUCT_REFERENCE)
                .where(PRODUCT_REFERENCE.SOURCE.eq("ONLINE"))
                .fetch(PRODUCT_REFERENCE.PRICE);
    }

    private long groupId(String name) {
        return dslContext.fetchSingle(ONLINE_GROUP, ONLINE_GROUP.NAME.eq(name)).getId();
    }

    private List<Long> listingIds(String groupName) {
        return dslContext
                .select(ONLINE_LISTING.ID)
                .from(ONLINE_LISTING)
                .where(ONLINE_LISTING.GROUP_ID.eq(groupId(groupName)))
                .orderBy(ONLINE_LISTING.ID)
                .fetch(ONLINE_LISTING.ID);
    }

    private List<Long> linkedProductIds(long groupId) {
        return dslContext
                .select(PRODUCT_SOURCE_CODE.PRODUCT_ID)
                .from(PRODUCT_SOURCE_CODE)
                .where(PRODUCT_SOURCE_CODE.SOURCE.eq("ONLINE"), PRODUCT_SOURCE_CODE.CODE.eq(String.valueOf(groupId)))
                .fetch(PRODUCT_SOURCE_CODE.PRODUCT_ID);
    }

    private ResultActions approve(long... groupIds) throws Exception {
        String ids = Arrays.stream(groupIds).mapToObj("\"%d\""::formatted).collect(Collectors.joining(","));
        return send(post(APPROVE).contentType(MediaType.APPLICATION_JSON).content("""
                        {"groupIds": [%s]}
                        """.formatted(ids)));
    }

    private ResultActions link(long groupId, Long productId, List<String> choices) throws Exception {
        return send(post(GROUPS + "/" + groupId + "/link")
                .contentType(MediaType.APPLICATION_JSON)
                .content("""
                        {"productId": %s, "listings": [%s]}
                        """.formatted(productId, choices.stream().collect(Collectors.joining(",")))));
    }

    private static List<String> choicesOf(List<Long> listingIds) {
        List<String> choices = new ArrayList<>();
        listingIds.forEach(id -> choices.add(choice(id, 5, true)));
        return choices;
    }

    private static String choice(long listingId, Integer packCount, boolean included) {
        return """
                {"id": "%d", "packCount": %s, "included": %s}""".formatted(listingId, packCount, included);
    }

    private ResultActions send(MockHttpServletRequestBuilder request) throws Exception {
        return sendAs(ADMIN_ID, request);
    }

    private ResultActions sendAs(long accountId, MockHttpServletRequestBuilder request) throws Exception {
        return mockMvc.perform(
                request.header(HttpHeaders.AUTHORIZATION, "Bearer " + accessTokenService.issueAccessToken(accountId)));
    }

    private static String read(ResultActions response, String path) throws Exception {
        return JsonPath.read(response.andReturn().getResponse().getContentAsString(), path);
    }
}
