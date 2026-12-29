package com.ganeum.source.service;

import com.ganeum.source.entity.FetchSource;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** 예약 작업 스레드가 하나라서 여기서 바로 받으면 검색 인덱스 갱신이 멈춘다. */
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "ganeum.collection.enabled", havingValue = "true")
class CollectionScheduler {

    private static final String KOREA = "Asia/Seoul";

    private final CollectionService collectionService;

    @Scheduled(cron = "0 0 4 * * *", zone = KOREA)
    void collectOnline() {
        collectionService.collectDueInBackground(List.of(FetchSource.ONLINE_PRICE));
    }

    // 가격은 상품마다 부르므로 새 상품을 먼저 알아야 한다.
    @Scheduled(cron = "0 0 5 * * *", zone = KOREA)
    void collectChamgagyeok() {
        collectionService.collectDueInBackground(
                List.of(FetchSource.CHAMGAGYEOK_GOOD, FetchSource.CHAMGAGYEOK_STORE, FetchSource.CHAMGAGYEOK_PRICE));
    }

    @Scheduled(cron = "0 0 6 * * *", zone = KOREA)
    void collectKamis() {
        collectionService.collectDueInBackground(List.of(FetchSource.KAMIS_RETAIL));
    }

    @Scheduled(cron = "0 0 7 * * *", zone = KOREA)
    void collectKosis() {
        collectionService.collectDueInBackground(List.of(FetchSource.KOSIS_INDEX));
    }
}
