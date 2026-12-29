package com.ganeum.source.service;

import lombok.Getter;
import lombok.RequiredArgsConstructor;

@Getter
@RequiredArgsConstructor
public class FetchProgress {

    private final long fetchId;
    private int receivedCount;
    private int savedCount;

    public void addReceived(int count) {
        receivedCount += count;
    }

    public void setSavedCount(int savedCount) {
        this.savedCount = savedCount;
    }

    public int getSkippedCount() {
        return receivedCount - savedCount;
    }
}
