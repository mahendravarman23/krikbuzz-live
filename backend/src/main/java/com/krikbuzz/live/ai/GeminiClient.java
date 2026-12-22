package com.krikbuzz.live.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.config.GeminiProperties;
import com.krikbuzz.live.exception.AiServiceUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.Semaphore;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Reusable Google Gemini API client using Spring RestClient with strict timeouts,
 * header-based API key authentication, and bounded concurrency.
 */
@Service
@EnableConfigurationProperties(GeminiProperties.class)
public class GeminiClient {

    private static final Logger log = LoggerFactory.getLogger(GeminiClient.class);

    private final GeminiProperties properties;
    private final ObjectMapper objectMapper;
    private final RestClient restClient;
    private final Semaphore concurrencyLimiter;

    private final AtomicLong totalCalls = new AtomicLong(0);
    private final AtomicLong failedCalls = new AtomicLong(0);
    private final AtomicLong safetyBlocks = new AtomicLong(0);

    public GeminiClient(GeminiProperties properties, ObjectMapper objectMapper) {
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.concurrencyLimiter = new Semaphore(properties.effectiveMaxConcurrentRequests());

        HttpClient httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofMillis(properties.effectiveConnectTimeoutMs()))
                .build();
        JdkClientHttpRequestFactory factory = new JdkClientHttpRequestFactory(httpClient);
        factory.setReadTimeout(Duration.ofMillis(properties.effectiveRequestTimeoutMs()));

        this.restClient = RestClient.builder()
                .baseUrl(properties.effectiveBaseUrl())
                .requestFactory(factory)
                .build();

        log.info("Gemini client initialized (model={}, baseUrl={}, configured={})",
                properties.effectiveModel(), properties.effectiveBaseUrl(), isConfigured());
    }

    public boolean isConfigured() {
        return properties.apiKey() != null && !properties.apiKey().isBlank();
    }

    public String getModelName() {
        return properties.effectiveModel();
    }

    /**
     * Invokes Gemini generateContent with structured JSON output.
     * Never logs API keys or user message contents.
     */
    public String generateStructuredJson(
            String systemInstruction,
            String userContent,
            Map<String, Object> responseSchema
    ) {
        if (!isConfigured()) {
            failedCalls.incrementAndGet();
            throw new AiServiceUnavailableException("AI moderation service is not configured");
        }

        boolean acquired = false;
        try {
            acquired = concurrencyLimiter.tryAcquire(properties.effectiveConnectTimeoutMs(), TimeUnit.MILLISECONDS);
            if (!acquired) {
                failedCalls.incrementAndGet();
                throw new AiServiceUnavailableException("AI service is busy; please retry shortly");
            }

            totalCalls.incrementAndGet();

            Map<String, Object> requestBody = Map.of(
                    "systemInstruction", Map.of(
                            "parts", List.of(Map.of("text", systemInstruction))
                    ),
                    "contents", List.of(
                            Map.of(
                                    "role", "user",
                                    "parts", List.of(Map.of("text", userContent))
                            )
                    ),
                    "generationConfig", Map.of(
                            "temperature", 0.0,
                            "responseMimeType", "application/json",
                            "responseSchema", responseSchema
                    )
            );

            String rawResponse = executeWithSingleTransientRetry(requestBody);
            return extractTextOrThrow(rawResponse);
        } catch (AiServiceUnavailableException ex) {
            throw ex;
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            failedCalls.incrementAndGet();
            throw new AiServiceUnavailableException("AI request interrupted", ex);
        } finally {
            if (acquired) {
                concurrencyLimiter.release();
            }
        }
    }

    private String executeWithSingleTransientRetry(Map<String, Object> requestBody) throws InterruptedException {
        for (int attempt = 1; attempt <= 2; attempt++) {
            try {
                return restClient.post()
                        .uri("/models/{model}:generateContent", properties.effectiveModel())
                        .header("x-goog-api-key", properties.apiKey())
                        .contentType(MediaType.APPLICATION_JSON)
                        .body(requestBody)
                        .retrieve()
                        .onStatus(HttpStatusCode::isError, (req, res) -> {
                            int status = res.getStatusCode().value();
                            String sanitizedError = extractSanitizedProviderError(res.getBody());
                            log.warn("Gemini API returned HTTP status {} ({})", status, sanitizedError);
                            throw new TransientProviderStatusException(status);
                        })
                        .body(String.class);
            } catch (TransientProviderStatusException ex) {
                if (attempt == 1 && ex.status >= 500) {
                    Thread.sleep(200);
                    continue;
                }
                failedCalls.incrementAndGet();
                throw new AiServiceUnavailableException("AI moderation service temporarily unavailable");
            } catch (RestClientException ex) {
                String causeName = ex.getCause() != null ? ex.getCause().getClass().getSimpleName() : ex.getClass().getSimpleName();
                log.warn("Gemini API request failed: {} ({})", ex.getClass().getSimpleName(), causeName);
                if (attempt == 1) {
                    Thread.sleep(200);
                    continue;
                }
                failedCalls.incrementAndGet();
                throw new AiServiceUnavailableException("AI moderation service temporarily unavailable", ex);
            }
        }
        failedCalls.incrementAndGet();
        throw new AiServiceUnavailableException("AI moderation service temporarily unavailable");
    }

    private String extractSanitizedProviderError(java.io.InputStream bodyStream) {
        if (bodyStream == null) {
            return "no error body";
        }
        try {
            byte[] bytes = bodyStream.readNBytes(2048);
            if (bytes.length == 0) {
                return "empty error body";
            }
            JsonNode root = objectMapper.readTree(bytes);
            JsonNode err = root.path("error");
            String providerStatus = err.path("status").asText("");
            String message = err.path("message").asText("");
            if (message.length() > 160) {
                message = message.substring(0, 160) + "...";
            }
            message = message.replaceAll("AIza[0-9A-Za-z_-]+", "[REDACTED]");
            if (providerStatus.isBlank() && message.isBlank()) {
                return "unparsed error payload";
            }
            return "status=" + providerStatus + ", reason=" + message;
        } catch (Exception ex) {
            return "unreadable error body";
        }
    }

    private static final class TransientProviderStatusException extends RuntimeException {
        private final int status;

        private TransientProviderStatusException(int status) {
            this.status = status;
        }
    }

    private String extractTextOrThrow(String rawResponse) {
        if (rawResponse == null || rawResponse.isBlank()) {
            failedCalls.incrementAndGet();
            throw new AiServiceUnavailableException("Empty response from AI provider");
        }
        try {
            JsonNode root = objectMapper.readTree(rawResponse);
            JsonNode promptFeedback = root.path("promptFeedback");
            if (!promptFeedback.isMissingNode() && promptFeedback.hasNonNull("blockReason")) {
                safetyBlocks.incrementAndGet();
                return "{\"allowed\":false,\"category\":\"ABUSE\",\"reason\":\"Blocked by provider safety filter\"}";
            }

            JsonNode candidates = root.path("candidates");
            if (!candidates.isArray() || candidates.isEmpty()) {
                failedCalls.incrementAndGet();
                throw new AiServiceUnavailableException("No candidates returned by AI provider");
            }

            JsonNode first = candidates.get(0);
            String finishReason = first.path("finishReason").asText("");
            if ("SAFETY".equalsIgnoreCase(finishReason) || "PROHIBITED_CONTENT".equalsIgnoreCase(finishReason)) {
                safetyBlocks.incrementAndGet();
                return "{\"allowed\":false,\"category\":\"ABUSE\",\"reason\":\"Blocked by provider safety filter\"}";
            }

            JsonNode parts = first.path("content").path("parts");
            if (!parts.isArray() || parts.isEmpty() || !parts.get(0).hasNonNull("text")) {
                failedCalls.incrementAndGet();
                throw new AiServiceUnavailableException("Malformed candidate content from AI provider");
            }

            return parts.get(0).get("text").asText();
        } catch (AiServiceUnavailableException ex) {
            throw ex;
        } catch (Exception ex) {
            failedCalls.incrementAndGet();
            throw new AiServiceUnavailableException("Invalid JSON envelope from AI provider", ex);
        }
    }

    public long getTotalCalls() {
        return totalCalls.get();
    }

    public long getFailedCalls() {
        return failedCalls.get();
    }

    public long getSafetyBlocks() {
        return safetyBlocks.get();
    }
}
