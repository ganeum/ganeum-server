package com.ganeum.global.error;

import java.net.URI;
import java.util.List;
import lombok.extern.slf4j.Slf4j;
import org.jspecify.annotations.Nullable;
import org.springframework.core.MethodParameter;
import org.springframework.dao.DataAccessResourceFailureException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ProblemDetail;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.transaction.CannotCreateTransactionException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.method.annotation.HandlerMethodValidationException;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    @ExceptionHandler(ApiException.class)
    ResponseEntity<Object> handleApiException(ApiException exception, WebRequest request) {
        ErrorCode errorCode = exception.getErrorCode();
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(errorCode.getStatus(), exception.getMessage());
        if (exception instanceof InvalidFieldException invalidField) {
            problem.setProperty("errors", invalidField.getViolations());
        }
        HttpHeaders headers = new HttpHeaders();
        if (exception instanceof RateLimitedException rateLimited) {
            // toSeconds가 초 아래를 버린다.
            headers.set(
                    HttpHeaders.RETRY_AFTER,
                    String.valueOf(rateLimited.getRetryAfter().toSeconds() + 1));
        }
        return handleExceptionInternal(exception, problem, headers, errorCode.getStatus(), request);
    }

    @ExceptionHandler(AuthenticationException.class)
    ResponseEntity<Object> handleUnauthenticated(AuthenticationException exception, WebRequest request) {
        return handleApiException(new ApiException(ErrorCode.UNAUTHENTICATED), request);
    }

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<Object> handleForbidden(AccessDeniedException exception, WebRequest request) {
        return handleApiException(new ApiException(ErrorCode.FORBIDDEN), request);
    }

    @ExceptionHandler({DataAccessResourceFailureException.class, CannotCreateTransactionException.class})
    ResponseEntity<Object> handleDatabaseUnavailable(Exception exception, WebRequest request) {
        log.error("DB에 연결하지 못했다", exception);
        return handleApiException(new ApiException(ErrorCode.DATA_UNAVAILABLE), request);
    }

    // 내부 메시지는 응답에 싣지 않고 로그에만 남긴다.
    @ExceptionHandler(Exception.class)
    ResponseEntity<Object> handleUnexpected(Exception exception, WebRequest request) {
        log.error("처리하지 못한 예외", exception);
        ErrorCode errorCode = ErrorCode.INTERNAL;
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(errorCode.getStatus(), errorCode.getDetail());
        return handleExceptionInternal(exception, problem, new HttpHeaders(), errorCode.getStatus(), request);
    }

    @Override
    protected ResponseEntity<Object> handleMethodArgumentNotValid(
            MethodArgumentNotValidException exception, HttpHeaders headers, HttpStatusCode status, WebRequest request) {
        List<FieldViolation> violations = exception.getBindingResult().getFieldErrors().stream()
                .map(fieldError -> new FieldViolation(fieldError.getField(), fieldError.getDefaultMessage()))
                .toList();
        return validationProblem(exception, violations, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleHandlerMethodValidationException(
            HandlerMethodValidationException exception,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        List<FieldViolation> violations = exception.getParameterValidationResults().stream()
                .flatMap(parameterResult -> parameterResult.getResolvableErrors().stream()
                        .map(parameterError -> new FieldViolation(
                                requestParameterName(parameterResult.getMethodParameter()),
                                parameterError.getDefaultMessage())))
                .toList();
        return validationProblem(exception, violations, headers, status, request);
    }

    // 자바 변수 이름이 아니라 요청에 쓰는 이름을 돌려준다.
    private static String requestParameterName(MethodParameter methodParameter) {
        RequestParam requestParam = methodParameter.getParameterAnnotation(RequestParam.class);
        if (requestParam != null && !requestParam.name().isEmpty()) {
            return requestParam.name();
        }
        if (requestParam != null && !requestParam.value().isEmpty()) {
            return requestParam.value();
        }
        return methodParameter.getParameterName();
    }

    private ResponseEntity<Object> validationProblem(
            Exception exception,
            List<FieldViolation> violations,
            HttpHeaders headers,
            HttpStatusCode status,
            WebRequest request) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(status, ErrorCode.VALIDATION.getDetail());
        problem.setProperty("errors", violations);
        return handleExceptionInternal(exception, problem, headers, status, request);
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(
            Exception exception,
            @Nullable Object body,
            HttpHeaders headers,
            HttpStatusCode statusCode,
            WebRequest request) {
        ResponseEntity<Object> response = super.handleExceptionInternal(exception, body, headers, statusCode, request);
        if (response != null && response.getBody() instanceof ProblemDetail problem) {
            ErrorCode errorCode = errorCodeOf(exception, statusCode);
            problem.setProperty("success", false);
            problem.setProperty("code", errorCode.getCode());
            // Spring 예외의 detail은 영어 개발자용 문장이라 사용자 문구로 바꾼다.
            if (!(exception instanceof ApiException)) {
                problem.setDetail(errorCode.getDetail());
            }
            if (problem.getInstance() == null && request instanceof ServletWebRequest servletRequest) {
                problem.setInstance(URI.create(servletRequest.getRequest().getRequestURI()));
            }
        }
        return response;
    }

    private static ErrorCode errorCodeOf(Exception exception, HttpStatusCode status) {
        if (exception instanceof ApiException apiException) {
            return apiException.getErrorCode();
        }
        if (status.value() == 404) {
            return ErrorCode.NOT_FOUND;
        }
        if (status.is4xxClientError()) {
            return ErrorCode.VALIDATION;
        }
        return ErrorCode.INTERNAL;
    }
}
