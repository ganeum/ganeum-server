package com.ganeum.global.error;

import java.time.Duration;
import lombok.Getter;

@Getter
public class RateLimitedException extends ApiException {

    private final Duration retryAfter;

    public RateLimitedException(String detail, Duration retryAfter) {
        super(ErrorCode.RATE_LIMITED, detail);
        this.retryAfter = retryAfter;
    }
}
