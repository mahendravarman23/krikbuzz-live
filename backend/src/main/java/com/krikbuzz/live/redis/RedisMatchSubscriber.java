package com.krikbuzz.live.redis;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.dto.BallResponse;
import com.krikbuzz.live.websocket.MatchWebSocketHub;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.connection.Message;
import org.springframework.data.redis.connection.MessageListener;
import org.springframework.data.redis.core.RedisCallback;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;

/**
 * Receives cross-instance Redis Pub/Sub events, forwards them to local WebSocket
 * sessions, and reconciles missed balls from PostgreSQL after Redis outages.
 */
@Service
@ConditionalOnProperty(prefix = "app.redis", name = "enabled", havingValue = "true")
public class RedisMatchSubscriber implements MessageListener {

    private static final Logger log = LoggerFactory.getLogger(RedisMatchSubscriber.class);

    private final ObjectMapper objectMapper;
    private final MatchWebSocketHub hub;
    private final StringRedisTemplate redisTemplate;
    private final RedisHealthTracker healthTracker;
    private final String instanceId;

    public RedisMatchSubscriber(
            ObjectMapper objectMapper,
            MatchWebSocketHub hub,
            StringRedisTemplate redisTemplate,
            RedisHealthTracker healthTracker,
            @Qualifier("redisInstanceId") String instanceId
    ) {
        this.objectMapper = objectMapper;
        this.hub = hub;
        this.redisTemplate = redisTemplate;
        this.healthTracker = healthTracker;
        this.instanceId = instanceId;
    }

    @Override
    public void onMessage(Message message, byte[] pattern) {
        try {
            healthTracker.markHealthy();
            String body = new String(message.getBody(), StandardCharsets.UTF_8);
            RedisEventEnvelope envelope = objectMapper.readValue(body, RedisEventEnvelope.class);
            if (envelope == null || envelope.matchId() == null) {
                return;
            }
            if (instanceId.equals(envelope.originInstanceId())) {
                // Origin instance already dispatched locally after commit
                return;
            }

            switch (envelope.eventType()) {
                case BALL -> {
                    BallResponse ball = objectMapper.readValue(envelope.payloadJson(), BallResponse.class);
                    hub.notifyBallCommittedAsync(envelope.matchId(), envelope.seq(), ball);
                }
                case COMMENTARY, CHAT, LEADERBOARD, INNINGS_SUMMARY ->
                        hub.notifyRawJsonAsync(envelope.matchId(), envelope.payloadJson());
            }
        } catch (Exception ex) {
            log.warn("Failed to process Redis Pub/Sub message: {}", ex.getClass().getSimpleName());
        }
    }

    @Scheduled(fixedDelay = 3000)
    public void checkAndReconcileAfterOutage() {
        try {
            String pong = redisTemplate.execute((RedisCallback<String>) connection -> connection.ping());
            if ("PONG".equalsIgnoreCase(pong)) {
                healthTracker.markHealthy();
                if (healthTracker.consumeNeedsReconciliation()) {
                    log.info("Redis connectivity restored; reconciling active WebSocket channels from PostgreSQL");
                    hub.reconcileActiveChannelsFromDatabase();
                }
            }
        } catch (Exception ex) {
            healthTracker.markDegraded(ex.getClass().getSimpleName());
        }
    }
}
