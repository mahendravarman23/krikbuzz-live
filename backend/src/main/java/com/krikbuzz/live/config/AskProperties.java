package com.krikbuzz.live.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for Ask the Match rate limiting.
 */
@ConfigurationProperties(prefix = "app.ai.ask")
public record AskProperties(
        int rateLimitPerMinute,
        int windowSeconds
) {
    public int effectiveRateLimit() {
        return rateLimitPerMinute > 0 ? rateLimitPerMinute : 5;
    }

    public int effectiveWindowSeconds() {
        return windowSeconds > 0 ? windowSeconds : 60;
    }
}
