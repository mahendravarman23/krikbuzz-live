package com.krikbuzz.live.redis;

import com.krikbuzz.live.config.RedisProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;

/**
 * Distributed leader lease for match simulation so at most one instance ticks per interval.
 */
@Service
@ConditionalOnProperty(prefix = "app.redis", name = "enabled", havingValue = "true")
public class RedisSimulatorLeaderService {

    private static final Logger log = LoggerFactory.getLogger(RedisSimulatorLeaderService.class);

    private final StringRedisTemplate redisTemplate;
    private final RedisProperties properties;
    private final RedisHealthTracker healthTracker;
    private final String instanceId;

    public RedisSimulatorLeaderService(
            StringRedisTemplate redisTemplate,
            RedisProperties properties,
            RedisHealthTracker healthTracker,
            @Qualifier("redisInstanceId") String instanceId
    ) {
        this.redisTemplate = redisTemplate;
        this.properties = properties;
        this.healthTracker = healthTracker;
        this.instanceId = instanceId;
    }

    public boolean tryAcquireTickLease(String matchId) {
        if (!properties.leaderLockEnabled()) {
            return true;
        }
        String key = "krikbuzz:sim:leader:" + matchId;
        try {
            String current = redisTemplate.opsForValue().get(key);
            if (instanceId.equals(current)) {
                redisTemplate.expire(key, Duration.ofMillis(properties.effectiveLeaderLockTtlMs()));
                return true;
            }
            Boolean acquired = redisTemplate.opsForValue().setIfAbsent(
                    key,
                    instanceId,
                    Duration.ofMillis(properties.effectiveLeaderLockTtlMs())
            );
            healthTracker.markHealthy();
            return Boolean.TRUE.equals(acquired);
        } catch (Exception ex) {
            healthTracker.markDegraded(ex.getClass().getSimpleName());
            log.warn("Redis simulator leader check failed ({}); proceeding with DB lock protection", ex.getClass().getSimpleName());
            return true;
        }
    }
}
