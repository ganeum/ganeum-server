package com.ganeum.source.service;

import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.entity.SourceFetch;
import com.ganeum.source.repository.command.SourceFetchRepository;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import lombok.RequiredArgsConstructor;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@Service
@RequiredArgsConstructor
public class SourceFetchService {

    // 가장 오래 걸리는 수집이 약 10분이다.
    private static final Duration MAX_RUNNING_TIME = Duration.ofHours(1);

    private final SourceFetchRepository sourceFetchRepository;
    private final JsonMapper jsonMapper;
    private final Clock clock;

    @Transactional
    public long start(FetchSource source, FetchParams params) {
        Instant now = clock.instant();
        sourceFetchRepository.failRunning(source, now.minus(MAX_RUNNING_TIME), "수집하는 도중에 서버가 꺼졌어요", now);
        try {
            return sourceFetchRepository
                    .saveAndFlush(SourceFetch.start(source, jsonMapper.writeValueAsString(params), now))
                    .getId();
        } catch (DataIntegrityViolationException exception) {
            throw new ApiException(ErrorCode.CONFLICT, "같은 출처를 이미 수집하고 있어요.");
        }
    }

    @Transactional
    public void succeed(FetchProgress progress) {
        find(progress).succeed(progress.getSavedCount(), progress.getSkippedCount(), clock.instant());
    }

    @Transactional
    public void fail(FetchProgress progress, String error) {
        find(progress).fail(error, progress.getSavedCount(), progress.getSkippedCount(), clock.instant());
    }

    private SourceFetch find(FetchProgress progress) {
        return sourceFetchRepository.findById(progress.getFetchId()).orElseThrow();
    }
}
