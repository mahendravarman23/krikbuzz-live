package com.krikbuzz.live.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration properties for Google Gemini API integration.
 */
@ConfigurationProperties(prefix = "app.gemini")
public record GeminiProperties(
        String apiKey,
        String model,
        String baseUrl,
        int connectTimeoutMs,
        int requestTimeoutMs,
        int maxConcurrentRequests
) {
    public String effectiveModel() {
        return (model != null && !model.isBlank()) ? model.trim() : "gemini-3.5-flash-lite";
    }

    public String effectiveBaseUrl() {
        return (baseUrl != null && !baseUrl.isBlank())
                ? baseUrl.trim().replaceAll("/+$", "")
                : "https://generativelanguage.googleapis.com/v1beta";
    }

    public int effectiveConnectTimeoutMs() {
        return connectTimeoutMs > 0 ? connectTimeoutMs : 2000;
    }

    public int effectiveRequestTimeoutMs() {
        return requestTimeoutMs > 0 ? requestTimeoutMs : 8000;
    }

    public int effectiveMaxConcurrentRequests() {
        return maxConcurrentRequests > 0 ? maxConcurrentRequests : 8;
    }
}
