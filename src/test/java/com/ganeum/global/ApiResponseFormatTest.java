package com.ganeum.global;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import java.net.URI;
import java.time.Instant;
import java.time.LocalDate;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

// 테스트 안의 클래스는 컴포넌트 스캔에서 빠져서 시험용 컨트롤러를 직접 등록한다.
@WebMvcTest(controllers = ApiResponseFormatTest.SampleController.class)
@AutoConfigureMockMvc(addFilters = false) // 응답 모양테스트라 Spring Security 필터는 끈다
@Import(ApiResponseFormatTest.SampleController.class)
class ApiResponseFormatTest {

    @Autowired
    MockMvc mockMvc;

    @Test
    void successIsWrappedInData() throws Exception {
        // when
        ResultActions response = mockMvc.perform(get("/test-only/sample"));

        // then
        response.andExpect(status().isOk())
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.name").value("계란"));
    }

    @Test
    void instantIsWrittenInKoreanTimeAndDateAsIsoDate() throws Exception {
        // when
        ResultActions response = mockMvc.perform(get("/test-only/sample"));

        // then
        response.andExpect(jsonPath("$.data.createdAt").value("2026-11-24T10:31:00+09:00"))
                .andExpect(jsonPath("$.data.asOf").value("2026-11-06"));
    }

    @Test
    void createdKeepsLocationAndWrapsBody() throws Exception {
        // when
        ResultActions response = mockMvc.perform(post("/test-only/sample")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\": \"계란\", \"price\": 8700}"));

        // then
        response.andExpect(status().isCreated())
                .andExpect(header().string("Location", "/test-only/sample/1"))
                .andExpect(jsonPath("$.success").value(true))
                .andExpect(jsonPath("$.data.name").value("계란"));
    }

    @Test
    void noContentHasNoBody() throws Exception {
        // when
        ResultActions response = mockMvc.perform(delete("/test-only/sample"));

        // then
        response.andExpect(status().isNoContent()).andExpect(content().string(""));
    }

    @Test
    void apiExceptionBecomesProblemDetailWithCode() throws Exception {
        // when
        ResultActions response = mockMvc.perform(get("/test-only/missing"));

        // then
        response.andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("ERR_NOT_FOUND"))
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.detail").value("찾을 수 없어요."))
                .andExpect(jsonPath("$.instance").value("/test-only/missing"))
                .andExpect(jsonPath("$.data").doesNotExist());
    }

    @ParameterizedTest
    @ValueSource(strings = {"connection-lost", "no-connection"})
    @DisplayName("DB에 연결하지 못하면 서버 오류가 아니라 잠시 뒤 다시 시도하라는 503이다")
    void databaseFailureIsDataUnavailable(String failure) throws Exception {
        // when
        ResultActions response = mockMvc.perform(get("/test-only/database/" + failure));

        // then
        response.andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("ERR_DATA_UNAVAILABLE"))
                .andExpect(jsonPath("$.detail").value("지금은 정보를 불러올 수 없어요. 잠시 후 다시 시도해 주세요."));
    }

    @Test
    void invalidBodyListsEachField() throws Exception {
        // when
        ResultActions response = mockMvc.perform(post("/test-only/sample")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"name\": \"\", \"price\": 0}"));

        // then
        response.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("ERR_VALIDATION"))
                .andExpect(jsonPath("$.errors.length()").value(2))
                .andExpect(jsonPath("$.errors[?(@.field == 'price')].message").value("1원 이상이어야 해요."))
                .andExpect(jsonPath("$.errors[?(@.field == 'name')].message").value("이름을 입력해 주세요."));
    }

    @Test
    void invalidQueryParameterListsItsName() throws Exception {
        // when
        ResultActions response = mockMvc.perform(get("/test-only/page").param("limit", "0"));

        // then
        response.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("ERR_VALIDATION"))
                .andExpect(jsonPath("$.errors[0].field").value("limit"))
                .andExpect(jsonPath("$.errors[0].message").value("1 이상이어야 해요."));
    }

    @Test
    void unreadableJsonIsValidationError() throws Exception {
        // when
        ResultActions response = mockMvc.perform(post("/test-only/sample")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{not json"));

        // then
        response.andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("ERR_VALIDATION"))
                .andExpect(jsonPath("$.detail").value("입력값을 확인해 주세요."));
    }

    @Test
    void unknownPathIsNotFound() throws Exception {
        // when
        ResultActions response = mockMvc.perform(get("/test-only/nowhere"));

        // then
        response.andExpect(status().isNotFound())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.code").value("ERR_NOT_FOUND"));
    }

    @Test
    void unexpectedErrorHidesInternalMessage() throws Exception {
        // when
        ResultActions response = mockMvc.perform(get("/test-only/boom"));

        // then
        response.andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.code").value("ERR_INTERNAL"))
                .andExpect(jsonPath("$.detail").value("잠시 후 다시 시도해 주세요."))
                .andExpect(content().string(not(containsString("secret"))));
    }

    record Sample(String name, Instant createdAt, LocalDate asOf) {}

    record SampleRequest(
            @NotBlank(message = "이름을 입력해 주세요.") String name,
            @Min(value = 1, message = "1원 이상이어야 해요.") int price) {}

    @RestController
    @RequestMapping("/test-only")
    static class SampleController {

        @GetMapping("/sample")
        Sample sample() {
            return new Sample("계란", Instant.parse("2026-11-24T01:31:00Z"), LocalDate.of(2026, 11, 6));
        }

        @PostMapping("/sample")
        ResponseEntity<Sample> create(@Valid @RequestBody SampleRequest request) {
            Sample created = new Sample(request.name(), Instant.parse("2026-11-24T01:31:00Z"), null);
            return ResponseEntity.created(URI.create("/test-only/sample/1")).body(created);
        }

        @DeleteMapping("/sample")
        ResponseEntity<Void> remove() {
            return ResponseEntity.noContent().build();
        }

        @GetMapping("/page")
        Sample page(@RequestParam @Min(value = 1, message = "1 이상이어야 해요.") int limit) {
            return sample();
        }

        @GetMapping("/missing")
        Sample missing() {
            throw new ApiException(ErrorCode.NOT_FOUND);
        }

        @GetMapping("/database/connection-lost")
        Sample loseConnection() {
            throw new DataAccessResourceFailureException("Communications link failure");
        }

        @GetMapping("/database/no-connection")
        Sample startTransaction() {
            throw new CannotCreateTransactionException("Could not open JPA EntityManager for transaction");
        }

        @GetMapping("/boom")
        Sample boom() {
            throw new IllegalStateException("secret internal detail");
        }
    }
}
