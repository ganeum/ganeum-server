package com.ganeum.source.repository.command;

import com.ganeum.source.entity.FetchSource;
import com.ganeum.source.entity.SourceFetch;
import java.time.Instant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;

public interface SourceFetchRepository extends JpaRepository<SourceFetch, Long> {

    @Modifying
    @Query("""
            update SourceFetch fetch
               set fetch.status = FAILED, fetch.error = :error, fetch.finishedAt = :now
             where fetch.source = :source and fetch.status = RUNNING and fetch.startedAt < :startedBefore
            """)
    void failRunning(FetchSource source, Instant startedBefore, String error, Instant now);
}
