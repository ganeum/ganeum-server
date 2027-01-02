package com.ganeum.global.error;

import lombok.Getter;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;

/** 「가늠 서버 API」 문서의 공통 오류 표와 같다. */
@Getter
@RequiredArgsConstructor
public enum ErrorCode {
    VALIDATION(HttpStatus.BAD_REQUEST, "ERR_VALIDATION", "입력값을 확인해 주세요."),
    UNAUTHENTICATED(HttpStatus.UNAUTHORIZED, "ERR_UNAUTHENTICATED", "로그인이 필요해요."),
    SOCIAL_TOKEN_INVALID(HttpStatus.UNAUTHORIZED, "ERR_SOCIAL_TOKEN_INVALID", "소셜 로그인을 확인하지 못했어요."),
    FORBIDDEN(HttpStatus.FORBIDDEN, "ERR_FORBIDDEN", "접근할 수 없어요."),
    LOGIN_REQUIRED(HttpStatus.FORBIDDEN, "ERR_LOGIN_REQUIRED", "로그인하면 계속 쓸 수 있어요."),
    NOT_FOUND(HttpStatus.NOT_FOUND, "ERR_NOT_FOUND", "찾을 수 없어요."),
    CONFLICT(HttpStatus.CONFLICT, "ERR_CONFLICT", "이미 처리된 요청이에요."),
    IDEMPOTENCY_KEY_REUSED(HttpStatus.CONFLICT, "ERR_IDEMPOTENCY_KEY_REUSED", "이미 처리한 요청이에요."),
    CHOICE_EXPIRED(HttpStatus.CONFLICT, "ERR_CHOICE_EXPIRED", "다시 조회해 주세요."),
    RATE_LIMITED(HttpStatus.TOO_MANY_REQUESTS, "ERR_RATE_LIMITED", "잠시 후 다시 시도해 주세요."),
    DATA_UNAVAILABLE(HttpStatus.SERVICE_UNAVAILABLE, "ERR_DATA_UNAVAILABLE", "지금은 정보를 불러올 수 없어요. 잠시 후 다시 시도해 주세요."),
    SOCIAL_UNAVAILABLE(
            HttpStatus.SERVICE_UNAVAILABLE, "ERR_SOCIAL_UNAVAILABLE", "지금은 소셜 로그인을 쓸 수 없어요. 잠시 후 다시 시도해 주세요."),
    INTERNAL(HttpStatus.INTERNAL_SERVER_ERROR, "ERR_INTERNAL", "잠시 후 다시 시도해 주세요.");

    private final HttpStatus status;
    private final String code;
    private final String detail;
}
