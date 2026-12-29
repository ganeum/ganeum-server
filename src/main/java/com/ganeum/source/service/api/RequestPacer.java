package com.ganeum.source.service.api;

import com.ganeum.source.service.SourceException;
import java.time.Duration;

class RequestPacer {

    private final long intervalNanos;
    private long nextTurnAt = System.nanoTime();

    RequestPacer(Duration interval) {
        this.intervalNanos = interval.toNanos();
    }

    synchronized void waitForTurn() {
        long waitNanos = nextTurnAt - System.nanoTime();
        if (waitNanos > 0) {
            sleep(waitNanos);
        }
        nextTurnAt = System.nanoTime() + intervalNanos;
    }

    private static void sleep(long nanos) {
        try {
            Thread.sleep(Duration.ofNanos(nanos));
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new SourceException("서버가 꺼지면서 수집을 멈췄어요", exception);
        }
    }
}
