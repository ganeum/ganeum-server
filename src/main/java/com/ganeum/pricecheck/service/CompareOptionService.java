package com.ganeum.pricecheck.service;

import com.ganeum.global.compare.CompareChannel;
import com.ganeum.global.compare.ComparePeriod;
import com.ganeum.global.region.Region;
import com.ganeum.pricecheck.dto.CompareOptionResponse;
import com.ganeum.pricecheck.dto.CompareOptionResponse.Defaults;
import com.ganeum.pricecheck.dto.CompareOptionResponse.Option;
import com.ganeum.pricecheck.repository.query.StoreRegionQueryRepository;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class CompareOptionService {

    // account 테이블의 기본값과 같아야 한다.
    private static final Defaults DEFAULTS = new Defaults(
            Region.NATIONAL.getCode(), CompareChannel.OFFLINE.name(), ComparePeriod.THREE_MONTHS.getCode());

    private final StoreRegionQueryRepository storeRegionQueryRepository;

    public CompareOptionResponse getOptions() {
        return new CompareOptionResponse(
                findRegions(),
                Arrays.stream(CompareChannel.values())
                        .map(channel -> new Option(channel.name(), channel.getDisplayName()))
                        .toList(),
                Arrays.stream(ComparePeriod.values())
                        .map(period -> new Option(period.getCode(), period.getDisplayName()))
                        .toList(),
                DEFAULTS);
    }

    private List<Option> findRegions() {
        Set<String> sidoCodes = storeRegionQueryRepository.findSidoCodes();
        return Arrays.stream(Region.values())
                .filter(region -> region == Region.NATIONAL || sidoCodes.contains(region.getCode()))
                .map(region -> new Option(region.getCode(), region.getDisplayName()))
                .toList();
    }
}
