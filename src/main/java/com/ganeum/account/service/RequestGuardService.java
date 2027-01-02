package com.ganeum.account.service;

import com.ganeum.account.RequestGuard;
import com.ganeum.account.UsageKind;
import com.ganeum.account.entity.IdempotencyKey;
import com.ganeum.account.repository.command.DailyUsageRepository;
import com.ganeum.account.repository.command.IdempotencyKeyRepository;
import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import com.ganeum.global.error.InvalidFieldException;
import com.ganeum.global.error.RateLimitedException;
import java.time.Clock;
import java.time.Duration;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.util.regex.Pattern;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Transactional(propagation = Propagation.MANDATORY)
class RequestGuardService implements RequestGuard {

    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");
    private static final Pattern KEY_FORMAT = Pattern.compile("[\\x21-\\x7E]{1,100}");

    private final IdempotencyKeyRepository idempotencyKeyRepository;
    private final DailyUsageRepository dailyUsageRepository;
    private final Clock clock;

    @Override
    public void rejectDuplicate(long accountId, String idempotencyKey, String endpoint) {
        if (!KEY_FORMAT.matcher(idempotencyKey).matches()) {
            throw new InvalidFieldException("Idempotency-Key", "Idempotency-Key는 영문, 숫자, 기호로 100자까지 보낼 수 있어요.");
        }
        try {
            idempotencyKeyRepository.saveAndFlush(
                    IdempotencyKey.create(accountId, idempotencyKey, endpoint, clock.instant()));
        } catch (DataIntegrityViolationException exception) {
            throw new ApiException(ErrorCode.IDEMPOTENCY_KEY_REUSED);
        }
    }

    @Override
    public int countUse(long accountId, UsageKind kind, int dailyLimit) {
        ZonedDateTime now = clock.instant().atZone(KOREA);
        dailyUsageRepository.increase(accountId, now.toLocalDate(), kind);
        int used = dailyUsageRepository.findUsed(accountId, now.toLocalDate(), kind);
        if (used > dailyLimit) {
            ZonedDateTime tomorrow = now.toLocalDate().plusDays(1).atStartOfDay(KOREA);
            throw new RateLimitedException(
                    "오늘은 " + dailyLimit + "번까지 쓸 수 있어요. 내일 다시 이용해 주세요.", Duration.between(now, tomorrow));
        }
        return dailyLimit - used;
    }
}
