package com.krikbuzz.live.redis;

import com.krikbuzz.live.service.ChatRateLimiter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;

import java.util.List;
import java.util.UUID;

/**
 * Atomic Redis-backed sliding-window rate limiter using a Lua script
 * (ZREMRANGEBYSCORE + ZCARD + ZADD + PEXPIRE) so limits apply across instances.
 */
public final class RedisSlidingWindowRateLimiter {

    private static final Logger log = LoggerFactory.getLogger(RedisSlidingWindowRateLimiter.class);

    private static final DefaultRedisScript<List> SLIDING_WINDOW_SCRIPT = new DefaultRedisScript<>(
            """
            local key = KEYS[1]
            local now = tonumber(ARGV[1])
            local windowMs = tonumber(ARGV[2])
            local maxAttempts = tonumber(ARGV[3])
            local member = ARGV[4]
            local cutoff = now - windowMs
            redis.call('ZREMRANGEBYSCORE', key, '-inf', cutoff)
            local count = redis.call('ZCARD', key)
            if count >= maxAttempts then
                local oldest = redis.call('ZRANGE', key, 0, 0, 'WITHSCORES')
                local oldestTs = now
                if oldest[2] then
                    oldestTs = tonumber(oldest[2])
                end
                local retryMs = math.max(1000, (oldestTs + windowMs) - now)
                return {0, retryMs}
            end
            redis.call('ZADD', key, now, member)
            redis.call('PEXPIRE', key, windowMs + 1000)
            return {1, 0}
            """,
            List.class
    );

    private RedisSlidingWindowRateLimiter() {
    }

    public static ChatRateLimiter.Decision tryAcquire(
            StringRedisTemplate redisTemplate,
            RedisHealthTracker healthTracker,
            String keyPrefix,
            UUID userId,
            long nowMs,
            long windowMs,
            int maxAttempts
    ) {
        try {
            String key = keyPrefix + userId;
            String member = nowMs + ":" + UUID.randomUUID();
            @SuppressWarnings("unchecked")
            List<Long> res = redisTemplate.execute(
                    SLIDING_WINDOW_SCRIPT,
                    List.of(key),
                    String.valueOf(nowMs),
                    String.valueOf(windowMs),
                    String.valueOf(maxAttempts),
                    member
            );
            if (res == null || res.isEmpty()) {
                return null;
            }
            if (healthTracker != null) {
                healthTracker.markHealthy();
            }
            long allowed = ((Number) res.get(0)).longValue();
            if (allowed == 1L) {
                return ChatRateLimiter.Decision.ok();
            }
            long retryMs = res.size() > 1 ? ((Number) res.get(1)).longValue() : 1000L;
            long retryAfterSeconds = (retryMs + 999L) / 1000L;
            return ChatRateLimiter.Decision.rejected(retryAfterSeconds);
        } catch (Exception ex) {
            if (healthTracker != null) {
                healthTracker.markDegraded(ex.getClass().getSimpleName());
            }
            log.warn("Redis rate limiter failed ({}); falling back to local window", ex.getClass().getSimpleName());
            return null;
        }
    }
}
