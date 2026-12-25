package com.ganeum.account.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.IntegrationTestSupport;
import com.ganeum.account.entity.Account;
import com.ganeum.account.entity.AccountKind;
import com.ganeum.account.repository.command.AccountRepository;
import com.jayway.jsonpath.JsonPath;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.RequestBuilder;
import org.springframework.test.web.servlet.ResultActions;

class GuestTokenApiTest extends IntegrationTestSupport {

    static final String DEVICE_ID = "5b2e8c1a-0000-4000-8000-000000000001";

    @Autowired
    AccountRepository accountRepository;

    @Test
    void issuesTokenAndStoresOnlyItsHash() throws Exception {
        // given
        Instant before = Instant.now();

        // when
        ResultActions response = mockMvc.perform(issueWithDeviceId(DEVICE_ID));

        // then
        String responseBody = response.andExpect(status().isCreated())
                .andExpect(jsonPath("$.success").value(true))
                .andReturn()
                .getResponse()
                .getContentAsString();

        String token = JsonPath.read(responseBody, "$.data.guestToken");
        String expiresAt = JsonPath.read(responseBody, "$.data.expiresAt");
        assertThat(token).startsWith("gst_").hasSizeGreaterThan(40);
        assertThat(expiresAt).endsWith("+09:00");
        assertThat(OffsetDateTime.parse(expiresAt).toInstant())
                .isBetween(
                        before.plus(Duration.ofDays(90)).minusSeconds(1),
                        Instant.now().plus(Duration.ofDays(90)));

        Account saved = accountRepository.findAll().getFirst();
        assertThat(saved.getKind()).isEqualTo(AccountKind.GUEST);
        assertThat(saved.getDeviceUuid()).isEqualTo(UUID.fromString(DEVICE_ID));
        assertThat(saved.getGuestTokenHash()).isEqualTo(sha256(token));
    }

    @Test
    void sameDeviceGetsNewAccountEachTime() throws Exception {
        // when
        String first = mockMvc.perform(issueWithDeviceId(DEVICE_ID))
                .andReturn()
                .getResponse()
                .getContentAsString();
        String second = mockMvc.perform(issueWithDeviceId(DEVICE_ID))
                .andReturn()
                .getResponse()
                .getContentAsString();

        // then
        List<Account> accounts = accountRepository.findAll();
        assertThat(accounts).hasSize(2);
        assertThat((String) JsonPath.read(first, "$.data.guestToken"))
                .isNotEqualTo(JsonPath.read(second, "$.data.guestToken"));
    }

    @Test
    void missingDeviceIdIsValidationError() throws Exception {
        // when
        ResultActions response = mockMvc.perform(issueRaw("{}"));

        // then
        response.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ERR_VALIDATION"))
                .andExpect(jsonPath("$.errors[0].field").value("deviceId"));
    }

    @Test
    void malformedDeviceIdIsValidationError() throws Exception {
        // when
        ResultActions response = mockMvc.perform(issueWithDeviceId("not-a-uuid"));

        // then
        response.andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("ERR_VALIDATION"));
        assertThat(accountRepository.count()).isZero();
    }

    private static RequestBuilder issueWithDeviceId(String deviceId) {
        return issueRaw("""
                {"deviceId": "%s"}
                """.formatted(deviceId));
    }

    private static RequestBuilder issueRaw(String requestJson) {
        return post("/api/v1/auth/guest")
                .contentType(MediaType.APPLICATION_JSON)
                .content(requestJson);
    }

    private static byte[] sha256(String token) throws Exception {
        return MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.UTF_8));
    }
}
