package com.krikbuzz.live.service;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe in-memory sliding-window rate limiter (5 attempts per 10 seconds per user).
 * Note: Single-instance only; multi-instance deployments require Redis-backed rate limiting.
 */
@Component
public class ChatRateLimiter {

    public static final int DEFAULT_MAX_ATTEMPTS = 5;
    public static final long DEFAULT_WINDOW_MS = 10_000L;
    private static final int MAX_TRACKED_USERS = 10_000;

    public record Decision(boolean allowed, long retryAfterSeconds) {
        public static Decision ok() {
            return new Decision(true, 0L);
        }

        public static Decision rejected(long retryAfterSeconds) {
            return new Decision(false, retryAfterSeconds);
        }
    }

    private static final class UserWindow {
        final Deque<Long> timestamps = new ArrayDeque<>(DEFAULT_MAX_ATTEMPTS + 1);
    }

    private final ConcurrentHashMap<UUID, UserWindow> windows = new ConcurrentHashMap<>();
    private final int maxAttempts;
    private final long windowMs;
    private final Clock clock;

    @Autowired
    public ChatRateLimiter() {
        this(DEFAULT_MAX_ATTEMPTS, DEFAULT_WINDOW_MS, Clock.systemUTC());
    }

    public ChatRateLimiter(int maxAttempts, long windowMs, Clock clock) {
        this.maxAttempts = maxAttempts;
        this.windowMs = windowMs;
        this.clock = clock;
    }

    public Decision tryAcquire(UUID userId) {
        long now = clock.millis();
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
                long oldest = window.timestamps.peekFirst();
                long remainingMs = Math.max(1L, (oldest + windowMs) - now);
                long retryAfterSeconds = (remainingMs + 999L) / 1000L;
                return Decision.rejected(retryAfterSeconds);
            }

            window.timestamps.addLast(now);
            return Decision.ok();
        }
    }

    private void evictExpired(long now) {
        long cutoff = now - windowMs;
        windows.entrySet().removeIf(entry -> {
            UserWindow w = entry.getValue();
            synchronized (w) {
                while (!w.timestamps.isEmpty() && w.timestamps.peekFirst() <= cutoff) {
                    w.timestamps.pollFirst();
                }
                return w.timestamps.isEmpty();
            }
        });
    }
}
