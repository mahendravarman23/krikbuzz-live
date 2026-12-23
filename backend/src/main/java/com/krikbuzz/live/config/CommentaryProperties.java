package com.krikbuzz.live.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for asynchronous batched AI ball commentary generation.
 */
@ConfigurationProperties(prefix = "app.ai.commentary")
public record CommentaryProperties(
        boolean enabled,
        int batchSize,
        long maxWaitMs,
        int maxConcurrentRequests,
        int maxAttempts,
        int backfillLimit,
        long claimLeaseMs
) {
    public int effectiveBatchSize() {
        return batchSize > 0 ? Math.min(batchSize, 25) : 10;
    }

    public long effectiveMaxWaitMs() {
        return maxWaitMs > 0 ? maxWaitMs : 15000L;
    }

    public int effectiveMaxConcurrentRequests() {
        return maxConcurrentRequests > 0 ? maxConcurrentRequests : 2;
    }

    public int effectiveMaxAttempts() {
        return maxAttempts > 0 ? maxAttempts : 3;
    }

    public int effectiveBackfillLimit() {
        return backfillLimit > 0 ? backfillLimit : 20;
    }

    public long effectiveClaimLeaseMs() {
        return claimLeaseMs > 0 ? claimLeaseMs : 30000L;
    }
}
