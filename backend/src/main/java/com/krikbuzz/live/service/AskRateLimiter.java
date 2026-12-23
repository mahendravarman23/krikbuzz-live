package com.krikbuzz.live.service;

import com.krikbuzz.live.config.AskProperties;
import com.krikbuzz.live.redis.RedisHealthTracker;
import com.krikbuzz.live.redis.RedisSlidingWindowRateLimiter;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe in-memory sliding-window rate limiter for Ask the Match
 * (default: 5 questions per 60 seconds per authenticated user).
 * Note: Single-instance only; multi-instance deployments require Redis-backed rate limiting.
 */
@Component
@EnableConfigurationProperties(AskProperties.class)
public class AskRateLimiter {

    private static final int MAX_TRACKED_USERS = 10_000;

    private static final class UserWindow {
        final Deque<Long> timestamps = new ArrayDeque<>();
    }

    private final ConcurrentHashMap<UUID, UserWindow> windows = new ConcurrentHashMap<>();
    private final int maxAttempts;
    private final long windowMs;
    private final Clock clock;
    private final Optional<StringRedisTemplate> redisTemplate;
    private final Optional<RedisHealthTracker> healthTracker;

    @Autowired
    public AskRateLimiter(
            AskProperties properties,
            Optional<StringRedisTemplate> redisTemplate,
            Optional<RedisHealthTracker> healthTracker
    ) {
        this(
                properties.effectiveRateLimit(),
                properties.effectiveWindowSeconds() * 1000L,
                Clock.systemUTC(),
                redisTemplate,
                healthTracker
        );
    }

    public AskRateLimiter(int maxAttempts, long windowMs, Clock clock) {
        this(maxAttempts, windowMs, clock, Optional.empty(), Optional.empty());
    }

    public AskRateLimiter(
            int maxAttempts,
            long windowMs,
            Clock clock,
            Optional<StringRedisTemplate> redisTemplate,
            Optional<RedisHealthTracker> healthTracker
    ) {
        this.maxAttempts = maxAttempts;
        this.windowMs = windowMs;
        this.clock = clock;
        this.redisTemplate = redisTemplate;
        this.healthTracker = healthTracker;
    }

    public ChatRateLimiter.Decision tryAcquire(UUID userId) {
        long now = clock.millis();
        if (redisTemplate.isPresent()) {
            ChatRateLimiter.Decision distributed = RedisSlidingWindowRateLimiter.tryAcquire(
                    redisTemplate.get(),
                    healthTracker.orElse(null),
                    "krikbuzz:ratelimit:ask:",
                    userId,
                    now,
                    windowMs,
                    maxAttempts
            );
            if (distributed != null) {
                return distributed;
            }
        }
        if (windows.size() > MAX_TRACKED_USERS) {
            evictExpired(now);
        }

        UserWindow window = windows.computeIfAbsent(userId, id -> new UserWindow());
        synchronized (window) {
            long cutoff = now - windowMs;
            while (!window.timestamps.isEmpty() && window.timestamps.peekFirst() <= cutoff) {
                window.timestamps.pollFirst();
            }
            if (window.timestamps.size() >= maxAttempts) {
                long oldest = window.timestamps.peekFirst() != null ? window.timestamps.peekFirst() : now;
                long retryMs = Math.max(1000L, (oldest + windowMs) - now);
                long retryAfterSeconds = (retryMs + 999L) / 1000L;
                return ChatRateLimiter.Decision.rejected(retryAfterSeconds);
            }
            window.timestamps.addLast(now);
            return ChatRateLimiter.Decision.ok();
        }
    }

    private void evictExpired(long now) {
        long cutoff = now - windowMs;
        windows.entrySet().removeIf(entry -> {
            synchronized (entry.getValue()) {
                Deque<Long> q = entry.getValue().timestamps;
                while (!q.isEmpty() && q.peekFirst() <= cutoff) {
                    q.pollFirst();
                }
                return q.isEmpty();
            }
        });
    }
}
