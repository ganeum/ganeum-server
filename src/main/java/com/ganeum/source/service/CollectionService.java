package com.ganeum.source.service;

import com.ganeum.global.error.ApiException;
import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.repository.query.SourceFetchQueryRepository;
import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Collectors;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.core.task.AsyncTaskExecutor;
import org.springframework.stereotype.Service;

@Slf4j
@Service
public class CollectionService {

    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");

    private final Map<FetchSource, SourceCollector> collectors;
    private final SourceFetchQueryRepository sourceFetchQueryRepository;
    private final SourceFetchService sourceFetchService;
    private final AsyncTaskExecutor applicationTaskExecutor;
    private final ApplicationEventPublisher eventPublisher;
    private final Clock clock;

    CollectionService(
            List<SourceCollector> collectors,
            SourceFetchQueryRepository sourceFetchQueryRepository,
            SourceFetchService sourceFetchService,
            AsyncTaskExecutor applicationTaskExecutor,
            ApplicationEventPublisher eventPublisher,
            Clock clock) {
        this.collectors = collectors.stream().collect(Collectors.toMap(SourceCollector::source, Function.identity()));
        this.sourceFetchQueryRepository = sourceFetchQueryRepository;
        this.sourceFetchService = sourceFetchService;
        this.applicationTaskExecutor = applicationTaskExecutor;
        this.eventPublisher = eventPublisher;
        this.clock = clock;
    }

    // @Transactional을 붙이면 실패할 때 이미 받은 값까지 사라진다.
    public long collect(FetchSource source, FetchParams params) {
        FetchProgress progress = new FetchProgress(sourceFetchService.start(source, params));
        run(source, params, progress, started -> collectors.get(source).collect(params, started));
        return progress.getFetchId();
    }

    public void collectDue(FetchSource source) {
        SourceCollector collector = collectors.get(source);
        LocalDate today = LocalDate.now(clock.withZone(KOREA));
        for (FetchParams params : collector.findDue(today, sourceFetchQueryRepository.findAttempts(source))) {
            FetchProgress progress;
            try {
                progress = new FetchProgress(sourceFetchService.start(source, params));
            } catch (ApiException exception) {
                log.info("이미 수집하고 있어서 건너뛴다: source={}", source);
                return;
            }
            if (!run(source, params, progress, started -> collector.collect(params, started))) {
                return;
            }
        }
    }

    public void collectDueInBackground(List<FetchSource> sources) {
        applicationTaskExecutor.execute(() -> sources.forEach(this::collectDueSafely));
    }

    // 여기서 잡지 않으면 뒤의 출처까지 받지 못한다.
    private void collectDueSafely(FetchSource source) {
        try {
            collectDue(source);
        } catch (RuntimeException exception) {
            log.error("수집을 시작하지 못했다: source={}", source, exception);
        }
    }

    public long collectInBackground(FetchSource source, FetchParams params) {
        return collectInBackground(
                source, params, progress -> collectors.get(source).collect(params, progress));
    }

    public long collectInBackground(FetchSource source, FetchParams params, Consumer<FetchProgress> collecting) {
        FetchProgress progress = new FetchProgress(sourceFetchService.start(source, params));
        applicationTaskExecutor.execute(() -> run(source, params, progress, collecting));
        return progress.getFetchId();
    }

    private boolean run(
            FetchSource source, FetchParams params, FetchProgress progress, Consumer<FetchProgress> collecting) {
        try {
            collecting.accept(progress);
            sourceFetchService.succeed(progress);
            publishCollected(source, params, progress.getFetchId());
            return true;
        } catch (RuntimeException exception) {
            log.error("수집 실패: source={}, fetchId={}", source, progress.getFetchId(), exception);
            sourceFetchService.fail(progress, describe(exception));
            return false;
        }
    }

    // 상품이나 기준가를 만들지 못해도 원본은 이미 받았으므로 회차를 실패로 바꾸지 않는다.
    private void publishCollected(FetchSource source, FetchParams params, long fetchId) {
        publishSafely(new SourceCollected(source));
        publishSafely(new PricesCollected(source, fetchId, params));
    }

    private void publishSafely(Object event) {
        try {
            eventPublisher.publishEvent(event);
        } catch (RuntimeException exception) {
            log.error("수집한 뒤의 처리를 끝내지 못했다: {}", event, exception);
        }
    }

    private static String describe(RuntimeException exception) {
        if (exception instanceof SourceException) {
            return exception.getMessage();
        }
        return "예상하지 못한 오류: " + exception.getClass().getSimpleName();
    }
}
