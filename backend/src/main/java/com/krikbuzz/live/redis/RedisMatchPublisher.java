package com.krikbuzz.live.redis;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.config.RedisProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

/**
 * Publishes committed domain events to per-match Redis Pub/Sub channels.
 */
@Service
@ConditionalOnProperty(prefix = "app.redis", name = "enabled", havingValue = "true")
public class RedisMatchPublisher {

    private static final Logger log = LoggerFactory.getLogger(RedisMatchPublisher.class);

    private final StringRedisTemplate redisTemplate;
    private final ObjectMapper objectMapper;
    private final RedisProperties properties;
    private final RedisHealthTracker healthTracker;
    private final String instanceId;

    public RedisMatchPublisher(
            StringRedisTemplate redisTemplate,
            ObjectMapper objectMapper,
            RedisProperties properties,
            RedisHealthTracker healthTracker,
            @Qualifier("redisInstanceId") String instanceId
    ) {
        this.redisTemplate = redisTemplate;
        this.objectMapper = objectMapper;
        this.properties = properties;
        this.healthTracker = healthTracker;
        this.instanceId = instanceId;
    }

    public String getInstanceId() {
        return instanceId;
    }

    public boolean publish(RedisEventEnvelope.EventType type, String matchId, long seq, Object payload) {
        try {
            String payloadJson = payload instanceof String s ? s : objectMapper.writeValueAsString(payload);
            RedisEventEnvelope envelope = new RedisEventEnvelope(type, instanceId, matchId, seq, payloadJson);
            String json = objectMapper.writeValueAsString(envelope);
            redisTemplate.convertAndSend(properties.effectiveChannelPrefix() + matchId, json);
            healthTracker.markHealthy();
            return true;
        } catch (Exception ex) {
            healthTracker.markDegraded(ex.getClass().getSimpleName());
            log.warn("Redis Pub/Sub publish failed for match {} ({}): {}", matchId, type, ex.getClass().getSimpleName());
            return false;
        }
    }
}
