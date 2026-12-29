package com.ganeum.source.service;

import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.repository.query.SourceFetchQueryRepository.FetchAttempt;
import java.time.LocalDate;
import java.util.List;

public interface SourceCollector {

    FetchSource source();

    /** 앞의 것이 실패하면 뒤의 것은 받지 않으므로 날짜가 이어져야 하면 오래된 것부터 돌려준다. */
    List<FetchParams> findDue(LocalDate today, List<FetchAttempt> attempts);

    /** 같은 조건으로 여러 번 불러도 행이 늘지 않아야 한다. */
    void collect(FetchParams params, FetchProgress progress);
}
