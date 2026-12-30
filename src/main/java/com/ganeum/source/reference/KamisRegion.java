package com.ganeum.source.reference;

import com.ganeum.global.region.Region;
import java.util.Map;
import java.util.Optional;

final class KamisRegion {

    private static final int REGION_PREFIX_LENGTH = 2;

    private static final Map<String, Region> REGIONS = Map.ofEntries(
            Map.entry("10", Region.NATIONAL),
            Map.entry("11", Region.SEOUL),
            Map.entry("21", Region.BUSAN),
            Map.entry("22", Region.DAEGU),
            Map.entry("23", Region.INCHEON),
            Map.entry("24", Region.JEONNAM_GWANGJU),
            Map.entry("25", Region.DAEJEON),
            Map.entry("26", Region.ULSAN),
            Map.entry("27", Region.SEJONG),
            Map.entry("31", Region.GYEONGGI),
            Map.entry("32", Region.GANGWON),
            Map.entry("33", Region.CHUNGBUK),
            Map.entry("34", Region.CHUNGNAM),
            Map.entry("35", Region.JEONBUK),
            Map.entry("36", Region.JEONNAM_GWANGJU),
            Map.entry("37", Region.GYEONGBUK),
            Map.entry("38", Region.GYEONGNAM),
            Map.entry("39", Region.JEJU));

    private KamisRegion() {}

    static Optional<Region> toRegion(String kamisRegionCode) {
        return Optional.ofNullable(REGIONS.get(kamisRegionCode.substring(0, REGION_PREFIX_LENGTH)));
    }
}
