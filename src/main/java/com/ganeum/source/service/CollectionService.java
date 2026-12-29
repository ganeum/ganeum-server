package com.ganeum.source.service;

import com.ganeum.source.entity.FetchSource;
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

    private final Map<FetchSource, SourceCollector> collectors;
    private final SourceFetchService sourceFetchService;
    private final AsyncTaskExecutor applicationTaskExecutor;
    private final ApplicationEventPublisher eventPublisher;

    CollectionService(
            List<SourceCollector> collectors,
            SourceFetchService sourceFetchService,
            AsyncTaskExecutor applicationTaskExecutor,
            ApplicationEventPublisher eventPublisher) {
        this.collectors = collectors.stream().collect(Collectors.toMap(SourceCollector::source, Function.identity()));
        this.sourceFetchService = sourceFetchService;
        this.applicationTaskExecutor = applicationTaskExecutor;
        this.eventPublisher = eventPublisher;
    }

    // @Transactional을 붙이면 실패할 때 이미 받은 값까지 사라진다.
    public long collect(FetchSource source, FetchParams params) {
        FetchProgress progress = new FetchProgress(sourceFetchService.start(source, params));
        run(source, progress, started -> collectors.get(source).collect(params, started));
        return progress.getFetchId();
    }

    public long collectInBackground(FetchSource source, FetchParams params, Consumer<FetchProgress> collecting) {
        FetchProgress progress = new FetchProgress(sourceFetchService.start(source, params));
        applicationTaskExecutor.execute(() -> run(source, progress, collecting));
        return progress.getFetchId();
    }

    private void run(FetchSource source, FetchProgress progress, Consumer<FetchProgress> collecting) {
        try {
            collecting.accept(progress);
            sourceFetchService.succeed(progress);
            publishCollected(source);
        } catch (RuntimeException exception) {
            log.error("수집 실패: source={}, fetchId={}", source, progress.getFetchId(), exception);
            sourceFetchService.fail(progress, describe(exception));
        }
    }

    // 상품을 만들지 못해도 원본은 이미 받았으므로 회차를 실패로 바꾸지 않는다.
    private void publishCollected(FetchSource source) {
        try {
            eventPublisher.publishEvent(new SourceCollected(source));
        } catch (RuntimeException exception) {
            log.error("수집한 원본으로 상품을 만들지 못했다: source={}", source, exception);
        }
    }

    private static String describe(RuntimeException exception) {
        if (exception instanceof SourceException) {
            return exception.getMessage();
        }
        return "예상하지 못한 오류: " + exception.getClass().getSimpleName();
    }
}
