package com.ganeum.source.entity;

import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;
import lombok.AccessLevel;
import lombok.Getter;
import lombok.NoArgsConstructor;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "source_fetch")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class SourceFetch {

    private static final int ERROR_MAX_LENGTH = 1000;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    private FetchSource source;

    @JdbcTypeCode(SqlTypes.JSON)
    private String params;

    @Enumerated(EnumType.STRING)
    private FetchStatus status;

    private int rowCount;

    private int skippedCount;

    private String error;

    private Instant startedAt;

    private Instant finishedAt;

    public static SourceFetch start(FetchSource source, String params, Instant startedAt) {
        SourceFetch sourceFetch = new SourceFetch();
        sourceFetch.source = source;
        sourceFetch.params = params;
        sourceFetch.status = FetchStatus.RUNNING;
        sourceFetch.startedAt = startedAt;
        return sourceFetch;
    }

    public void succeed(int rowCount, int skippedCount, Instant finishedAt) {
        finish(FetchStatus.SUCCEEDED, rowCount, skippedCount, finishedAt);
    }

    public void fail(String error, int rowCount, int skippedCount, Instant finishedAt) {
        finish(FetchStatus.FAILED, rowCount, skippedCount, finishedAt);
        this.error = error.substring(0, Math.min(error.length(), ERROR_MAX_LENGTH));
    }

    private void finish(FetchStatus status, int rowCount, int skippedCount, Instant finishedAt) {
        this.status = status;
        this.rowCount = rowCount;
        this.skippedCount = skippedCount;
        this.finishedAt = finishedAt;
    }
}
