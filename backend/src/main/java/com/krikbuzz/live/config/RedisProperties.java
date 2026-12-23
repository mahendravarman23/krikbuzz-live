package com.krikbuzz.live.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for optional Redis Pub/Sub scaling and distributed coordination.
 */
@ConfigurationProperties(prefix = "app.redis")
public record RedisProperties(
        boolean enabled,
        String url,
        String channelPrefix,
        boolean leaderLockEnabled,
        long leaderLockTtlMs
) {
    public String effectiveUrl() {
        return (url != null && !url.isBlank()) ? url.trim() : "redis://localhost:6379";
    }

    public String effectiveChannelPrefix() {
        return (channelPrefix != null && !channelPrefix.isBlank()) ? channelPrefix.trim() : "krikbuzz:match:";
    }

    public long effectiveLeaderLockTtlMs() {
        return leaderLockTtlMs > 0 ? leaderLockTtlMs : 4000L;
    }
}
