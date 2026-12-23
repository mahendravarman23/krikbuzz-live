package com.krikbuzz.live.redis;

import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Tracks live Redis Pub/Sub connectivity honestly so outages are surfaced
 * and missed database events are reconciled upon recovery.
 */
@Component
public class RedisHealthTracker {

    private final AtomicBoolean healthy = new AtomicBoolean(true);
    private final AtomicBoolean needsReconciliation = new AtomicBoolean(false);
    private final AtomicReference<Instant> lastFailureAt = new AtomicReference<>();
    private final AtomicReference<String> lastFailureReason = new AtomicReference<>();

    public void markHealthy() {
        healthy.set(true);
    }

    public void markDegraded(String reason) {
        healthy.set(false);
        needsReconciliation.set(true);
        lastFailureAt.set(Instant.now());
        lastFailureReason.set(reason);
    }

    public boolean isHealthy() {
        return healthy.get();
    }

    public boolean consumeNeedsReconciliation() {
        return needsReconciliation.getAndSet(false);
    }

    public Instant getLastFailureAt() {
        return lastFailureAt.get();
    }

    public String getLastFailureReason() {
        return lastFailureReason.get();
    }
}
