package com.ganeum.source.service.chamgagyeok;

import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.repository.bulk.ChamgagyeokBulkRepository;
import com.ganeum.source.repository.bulk.ChamgagyeokBulkRepository.ChamgagyeokStore;
import com.ganeum.source.repository.query.SourceFetchQueryRepository.FetchAttempt;
import com.ganeum.source.service.FetchParams;
import com.ganeum.source.service.FetchProgress;
import com.ganeum.source.service.SourceCollector;
import com.ganeum.source.service.SourceException;
import com.ganeum.source.service.api.SourceRecord;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
class ChamgagyeokStoreCollector implements SourceCollector {

    private static final Map<String, String> STORE_TYPES =
            Map.of("LM", "대형마트", "SM", "슈퍼마켓", "DP", "백화점", "CS", "편의점", "MF", "제조사");

    // 참가격이 쓰는 자체 지역 번호이고, 합쳐진 광주와 전남에는 옛 번호(0202, 0212)가 남아 있다.
    private static final Map<String, String> SIDO_CODES = Map.ofEntries(
            Map.entry("0201", "11"),
            Map.entry("0202", "12"),
            Map.entry("0203", "27"),
            Map.entry("0204", "30"),
            Map.entry("0205", "26"),
            Map.entry("0206", "31"),
            Map.entry("0207", "28"),
            Map.entry("0208", "51"),
            Map.entry("0209", "41"),
            Map.entry("0210", "48"),
            Map.entry("0211", "47"),
            Map.entry("0212", "12"),
            Map.entry("0213", "52"),
            Map.entry("0214", "44"),
            Map.entry("0215", "43"),
            Map.entry("0216", "50"),
            Map.entry("0217", "36"),
            Map.entry("0218", "12"));

    private static final int SIDO_PREFIX_LENGTH = 4;

    private final ChamgagyeokClient chamgagyeokClient;
    private final ChamgagyeokBulkRepository chamgagyeokBulkRepository;

    @Override
    public FetchSource source() {
        return FetchSource.CHAMGAGYEOK_STORE;
    }

    @Override
    public List<FetchParams> findDue(LocalDate today, List<FetchAttempt> attempts) {
        return List.of(FetchParams.none());
    }

    @Override
    public void collect(FetchParams params, FetchProgress progress) {
        List<ChamgagyeokStore> stores = chamgagyeokClient.getStores().stream()
                .map(ChamgagyeokStoreCollector::toStore)
                .toList();
        if (stores.isEmpty()) {
            throw new SourceException("참가격이 매장을 하나도 보내지 않았어요");
        }
        chamgagyeokBulkRepository.overwriteStores(progress.getFetchId(), stores);
        progress.addReceived(stores.size());
        progress.setSavedCount(stores.size());
    }

    private static ChamgagyeokStore toStore(SourceRecord record) {
        String storeTypeCode = record.required("entpTypeCode");
        String areaCode = record.required("entpAreaCode");
        return new ChamgagyeokStore(
                record.requiredLong("entpId"),
                record.required("entpName"),
                STORE_TYPES.getOrDefault(storeTypeCode, storeTypeCode),
                address(record),
                SIDO_CODES.get(areaCode.substring(0, SIDO_PREFIX_LENGTH)),
                record.optional("areaDetailCode"));
    }

    private static String address(SourceRecord record) {
        if (record.optional("roadAddrBasic") == null) {
            return joinNonNull(record.optional("plmkAddrBasic"), record.optional("plmkAddrDetail"));
        }
        return joinNonNull(record.optional("roadAddrBasic"), record.optional("roadAddrDetail"));
    }

    private static String joinNonNull(String basicAddress, String detailAddress) {
        return Stream.of(basicAddress, detailAddress).filter(Objects::nonNull).collect(Collectors.joining(" "));
    }
}
