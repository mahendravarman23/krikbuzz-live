package com.krikbuzz.live.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for the automatic ball-by-ball match simulator.
 */
@ConfigurationProperties(prefix = "app.simulator")
public record SimulationProperties(
        boolean enabled,
        long intervalMs,
        String matchId
) {
    public long effectiveIntervalMs() {
        return intervalMs > 0 ? intervalMs : 2000L;
    }

    public String effectiveMatchId() {
        return (matchId != null && !matchId.isBlank()) ? matchId.trim() : "demo";
    }
}
