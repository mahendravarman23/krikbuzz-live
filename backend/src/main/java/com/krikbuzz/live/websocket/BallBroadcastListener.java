package com.krikbuzz.live.websocket;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.redis.RedisEventEnvelope;
import com.krikbuzz.live.redis.RedisMatchPublisher;
import com.krikbuzz.live.simulator.BallCommittedEvent;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Map;
import java.util.Optional;

/**
 * Listens for committed domain events strictly after PostgreSQL transaction commit.
 * Broadcasts locally and publishes to Redis Pub/Sub when enabled.
 */
@Component
public class BallBroadcastListener {

    private final MatchWebSocketHub hub;
    private final Optional<RedisMatchPublisher> redisPublisher;
    private final ObjectMapper objectMapper;

    @Autowired
    public BallBroadcastListener(
            MatchWebSocketHub hub,
            Optional<RedisMatchPublisher> redisPublisher,
            ObjectMapper objectMapper
    ) {
        this.hub = hub;
        this.redisPublisher = redisPublisher;
        this.objectMapper = objectMapper;
    }

    public BallBroadcastListener(MatchWebSocketHub hub) {
        this(hub, Optional.empty(), new ObjectMapper());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onBallCommitted(BallCommittedEvent event) {
        hub.notifyBallCommittedAsync(event.matchId(), event.seq(), event.ball());
        redisPublisher.ifPresent(pub -> {
            pub.publish(RedisEventEnvelope.EventType.BALL, event.matchId(), event.seq(), event.ball());
            if (event.ball().leaderboardChanged()) {
                pub.publish(
                        RedisEventEnvelope.EventType.LEADERBOARD,
                        event.matchId(),
                        event.seq(),
                        Map.of(
                                "type", "leaderboard_update",
                                "matchId", event.matchId(),
                                "seq", event.seq()
                        )
                );
            }
        });
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onChatCommitted(ChatCommittedEvent event) {
        hub.notifyChatCommittedAsync(event.matchId(), event.message());
        redisPublisher.ifPresent(pub ->
                pub.publish(RedisEventEnvelope.EventType.CHAT, event.matchId(), 0L, event.message())
        );
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCommentaryUpdated(CommentaryUpdatedEvent event) {
        hub.notifyCommentaryUpdatedAsync(event.matchId(), event);
        redisPublisher.ifPresent(pub ->
                pub.publish(RedisEventEnvelope.EventType.COMMENTARY, event.matchId(), event.ballSeq(), event.toWsMessage())
        );
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onInningsSummaryUpdated(InningsSummaryUpdatedEvent event) {
        try {
            String json = objectMapper.writeValueAsString(event.summary());
            hub.notifyRawJsonAsync(event.matchId(), json);
            redisPublisher.ifPresent(pub ->
                    pub.publish(RedisEventEnvelope.EventType.INNINGS_SUMMARY, event.matchId(), 0L, json)
            );
        } catch (Exception ignored) {
        }
    }
}
