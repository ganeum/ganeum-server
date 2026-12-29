package com.ganeum.source.service;

import com.ganeum.global.error.ApiException;
import com.ganeum.global.error.ErrorCode;
import com.ganeum.global.pagination.IdCursor;
import com.ganeum.source.dto.PriceSourceListResponse;
import com.ganeum.source.dto.PriceSourceListResponse.PriceSource;
import com.ganeum.source.dto.SourceFetchListResponse;
import com.ganeum.source.dto.SourceFetchResponse;
import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.entity.FetchStatus;
import com.ganeum.source.repository.query.LatestPriceDateQueryRepository;
import com.ganeum.source.repository.query.SourceFetchQueryRepository;
import com.ganeum.source.repository.query.SourceFetchQueryRepository.SourceFetchDetails;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

@Service
@RequiredArgsConstructor
public class SourceFetchAdminService {

    private static final DateTimeFormatter MONTH_DAY = DateTimeFormatter.ofPattern("MM-dd");

    private final SourceFetchQueryRepository sourceFetchQueryRepository;
    private final LatestPriceDateQueryRepository latestPriceDateQueryRepository;
    private final CollectionService collectionService;
    private final JsonMapper jsonMapper;

    public PriceSourceListResponse getSources() {
        return new PriceSourceListResponse(List.of(
                toSource(
                        FetchSource.KAMIS_RETAIL,
                        "KAMIS 소매가격",
                        "농축수산 판정",
                        "평일마다",
                        latestPriceDateQueryRepository
                                .findKamis()
                                .map(LocalDate::toString)
                                .orElse(null)),
                toSource(
                        FetchSource.CHAMGAGYEOK_PRICE,
                        "참가격 매장 가격",
                        "가공식품, 음료, 과자, 생활용품 판정",
                        "2~6주마다",
                        latestPriceDateQueryRepository
                                .findChamgagyeok()
                                .map(LocalDate::toString)
                                .orElse(null)),
                toSource(
                        FetchSource.ONLINE_PRICE,
                        "온라인 수집 가격",
                        "온라인 판정",
                        "매일, 약 11일 늦음",
                        latestPriceDateQueryRepository
                                .findOnline()
                                .map(LocalDate::toString)
                                .orElse(null)),
                toSource(
                        FetchSource.KOSIS_INDEX,
                        "KOSIS 물가지수",
                        "추이 그래프",
                        "매달",
                        latestPriceDateQueryRepository
                                .findKosis()
                                .map(month -> YearMonth.from(month).toString())
                                .orElse(null))));
    }

    // 한 개 더 읽어서 다음 페이지가 있는지 안다.
    public SourceFetchListResponse getFetches(FetchSource source, FetchStatus status, String cursor, int limit) {
        List<SourceFetchResponse> fetchedItems =
                sourceFetchQueryRepository.findPage(source, status, IdCursor.decode(cursor), limit + 1).stream()
                        .map(this::toResponse)
                        .toList();
        if (fetchedItems.size() <= limit) {
            return new SourceFetchListResponse(fetchedItems, null);
        }
        List<SourceFetchResponse> pageItems = fetchedItems.subList(0, limit);
        return new SourceFetchListResponse(
                pageItems, IdCursor.encode(pageItems.getLast().id()));
    }

    public SourceFetchResponse retry(long fetchId) {
        SourceFetchDetails failedFetch = findDetails(fetchId);
        if (!failedFetch.retryable()) {
            throw new ApiException(ErrorCode.CONFLICT, "이미 다시 수집했거나 다시 수집할 수 없는 기록이에요.");
        }
        long newFetchId = collectionService.collectInBackground(
                FetchSource.valueOf(failedFetch.source()), readParams(failedFetch));
        return toResponse(findDetails(newFetchId));
    }

    private SourceFetchDetails findDetails(long fetchId) {
        return sourceFetchQueryRepository.findDetails(fetchId).orElseThrow(() -> new ApiException(ErrorCode.NOT_FOUND));
    }

    private PriceSource toSource(FetchSource source, String name, String use, String refresh, String latestDate) {
        SourceFetchResponse lastFetch = sourceFetchQueryRepository.findPage(source, null, 0, 1).stream()
                .map(this::toResponse)
                .findFirst()
                .orElse(null);
        return new PriceSource(source.name(), name, use, refresh, latestDate, lastFetch);
    }

    private SourceFetchResponse toResponse(SourceFetchDetails details) {
        return new SourceFetchResponse(
                details.id(),
                details.source(),
                labelOf(FetchSource.valueOf(details.source()), readParams(details)),
                details.status(),
                details.rowCount(),
                details.skippedCount(),
                details.error(),
                details.startedAt(),
                details.finishedAt(),
                details.retryable());
    }

    private FetchParams readParams(SourceFetchDetails details) {
        return jsonMapper.readValue(details.params().data(), FetchParams.class);
    }

    private static String labelOf(FetchSource source, FetchParams params) {
        return switch (source) {
            case KAMIS_RETAIL -> "%s~%s 조사분".formatted(monthDay(params.from()), monthDay(params.to()));
            case CHAMGAGYEOK_PRICE -> monthDay(params.to()) + " 조사분";
            case ONLINE_PRICE -> monthDay(params.to()) + " 가격";
            case KOSIS_INDEX -> YearMonth.from(params.to()) + " 지수";
            case CHAMGAGYEOK_CSV -> params.file();
            case CHAMGAGYEOK_GOOD -> "상품 정보";
            case CHAMGAGYEOK_STORE -> "매장 정보";
        };
    }

    private static String monthDay(LocalDate date) {
        return date.format(MONTH_DAY);
    }
}
