package com.krikbuzz.live.websocket;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.config.WebSocketProperties;
import com.krikbuzz.live.dto.BallResponse;
import com.krikbuzz.live.dto.ChatMessageResponse;
import com.krikbuzz.live.entity.Ball;
import com.krikbuzz.live.entity.Match;
import com.krikbuzz.live.repository.BallRepository;
import com.krikbuzz.live.repository.MatchRepository;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;

import java.util.List;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Thread-safe, per-match WebSocket session registry and ordered after-commit dispatcher.
 */
@Service
public class MatchWebSocketHub {

    private static final Logger log = LoggerFactory.getLogger(MatchWebSocketHub.class);

    private final MatchRepository matchRepository;
    private final BallRepository ballRepository;
    private final ObjectMapper objectMapper;
    private final WebSocketProperties properties;
    private final WebSocketMetrics metrics;

    private final ConcurrentHashMap<String, MatchChannel> channels = new ConcurrentHashMap<>();
    private final ExecutorService writerExecutor;
    private final ExecutorService replayExecutor;

    public MatchWebSocketHub(
            MatchRepository matchRepository,
            BallRepository ballRepository,
            ObjectMapper objectMapper,
            WebSocketProperties properties,
            WebSocketMetrics metrics
    ) {
        this.matchRepository = matchRepository;
        this.ballRepository = ballRepository;
        this.objectMapper = objectMapper;
        this.properties = properties;
        this.metrics = metrics;
        this.writerExecutor = Executors.newFixedThreadPool(properties.effectiveWriterThreads());
        this.replayExecutor = Executors.newFixedThreadPool(Math.max(4, properties.effectiveWriterThreads() / 2));
    }

    @PreDestroy
    public void shutdown() {
        writerExecutor.shutdownNow();
        replayExecutor.shutdownNow();
    }

    public void registerAndReplay(String matchId, long since, WebSocketSession session) {
        MatchChannel channel = channels.computeIfAbsent(matchId, MatchChannel::new);
        WebSocketSessionClient client = new WebSocketSessionClient(
                matchId,
                session,
                since,
                properties.effectiveQueueCapacity(),
                properties.effectiveSendTimeLimitMs(),
                properties.effectiveMaxBufferSize(),
                writerExecutor,
                metrics,
                () -> removeClient(channel, session.getId())
        );

        channel.sessions.put(session.getId(), client);
        metrics.incrementConnections();

        long highWaterSeq = captureHighWaterAndSync(channel);
        replayExecutor.execute(() -> runReplayAndGoLive(channel, client, since, highWaterSeq));
    }

    public void unregister(String matchId, WebSocketSession session) {
        MatchChannel channel = channels.get(matchId);
        if (channel == null) {
            return;
        }
        removeClient(channel, session.getId());
    }

    public void notifyBallCommittedAsync(String matchId, long seq, BallResponse ball) {
        MatchChannel channel = channels.get(matchId);
        if (channel == null || channel.sessions.isEmpty()) {
            return;
        }
        writerExecutor.execute(() -> dispatchUpTo(channel, seq, ball));
    }

    public void notifyChatCommittedAsync(String matchId, ChatMessageResponse chatMessage) {
        MatchChannel channel = channels.get(matchId);
        if (channel == null || channel.sessions.isEmpty()) {
            return;
        }
        writerExecutor.execute(() -> {
            String json = serializeObject(chatMessage);
            Set<String> sessionIds = Set.copyOf(channel.sessions.keySet());
            for (String id : sessionIds) {
                WebSocketSessionClient client = channel.sessions.get(id);
                if (client != null) {
                    client.enqueueChat(json);
                }
            }
        });
    }

    public void notifyCommentaryUpdatedAsync(String matchId, CommentaryUpdatedEvent event) {
        notifyRawJsonAsync(matchId, serializeObject(event.toWsMessage()));
    }

    public void notifyRawJsonAsync(String matchId, String json) {
        MatchChannel channel = channels.get(matchId);
        if (channel == null || channel.sessions.isEmpty()) {
            return;
        }
        writerExecutor.execute(() -> {
            Set<String> sessionIds = Set.copyOf(channel.sessions.keySet());
            for (String id : sessionIds) {
                WebSocketSessionClient client = channel.sessions.get(id);
                if (client != null) {
                    client.enqueueChat(json);
                }
            }
        });
    }

    public void reconcileActiveChannelsFromDatabase() {
        recoverActiveChannels();
    }

    /**
     * Lightweight recovery check for active channels in case an after-commit callback was missed.
     */
    public void recoverActiveChannels() {
        for (MatchChannel channel : channels.values()) {
            if (channel.sessions.isEmpty()) {
                continue;
            }
            matchRepository.findById(channel.matchId).ifPresent(match -> {
                if (match.getLastSeq() > channel.contiguousBroadcastSeq.get()) {
                    dispatchUpTo(channel, match.getLastSeq(), null);
                }
            });
        }
    }

    public int getActiveSessionCount(String matchId) {
        MatchChannel channel = channels.get(matchId);
        return channel == null ? 0 : channel.sessions.size();
    }

    public void resetChannel(String matchId) {
        channels.remove(matchId);
    }

    private long captureHighWaterAndSync(MatchChannel channel) {
        synchronized (channel.dispatchLock) {
            if (channel.contiguousBroadcastSeq.get() < 0) {
                long head = matchRepository.findById(channel.matchId)
                        .map(Match::getLastSeq)
                        .orElse(0L);
                channel.contiguousBroadcastSeq.set(head);
            } else {
                matchRepository.findById(channel.matchId).ifPresent(match -> {
                    if (match.getLastSeq() > channel.contiguousBroadcastSeq.get()) {
                        dispatchLocked(channel, match.getLastSeq(), null);
                    }
                });
            }
            return channel.contiguousBroadcastSeq.get();
        }
    }

    private void runReplayAndGoLive(
            MatchChannel channel,
            WebSocketSessionClient client,
            long since,
            long highWaterSeq
    ) {
        try {
            long cursor = since;
            int batchSize = properties.effectiveReplayBatchSize();

            while (cursor < highWaterSeq && !client.isClosed()) {
                List<Ball> batch = ballRepository.findReplayBallsRange(
                        channel.matchId,
                        cursor,
                        highWaterSeq,
                        PageRequest.of(0, batchSize)
                );
                if (batch.isEmpty()) {
                    break;
                }
                for (Ball ball : batch) {
                    if (client.isClosed()) {
                        return;
                    }
                    String json = serializeBall(BallResponse.from(ball));
                    if (!client.sendReplayMessage(ball.getSeq(), json)) {
                        return;
                    }
                    cursor = ball.getSeq();
                }
            }
            client.finishReplayAndGoLive();
        } catch (Exception ex) {
            log.error("WebSocket replay failed for match {} session {}", channel.matchId, client.getRawSession().getId(), ex);
            client.closeWithStatus(CloseStatus.SERVER_ERROR, "Replay failed");
        }
    }

    private void dispatchUpTo(MatchChannel channel, long targetSeq, BallResponse hintedBall) {
        synchronized (channel.dispatchLock) {
            dispatchLocked(channel, targetSeq, hintedBall);
        }
    }

    private void dispatchLocked(MatchChannel channel, long targetSeq, BallResponse hintedBall) {
        if (channel.contiguousBroadcastSeq.get() < 0) {
            long head = matchRepository.findById(channel.matchId)
                    .map(Match::getLastSeq)
                    .orElse(0L);
            channel.contiguousBroadcastSeq.set(Math.min(head, Math.max(0L, targetSeq - 1)));
        }

        long current = channel.contiguousBroadcastSeq.get();
        if (targetSeq <= current) {
            return;
        }

        if (targetSeq == current + 1 && hintedBall != null) {
            String json = serializeBall(hintedBall);
            channel.contiguousBroadcastSeq.set(targetSeq);
            broadcastJson(channel, targetSeq, json);
            return;
        }

        // Gap or out-of-order after-commit callback: fetch contiguous committed sequence range from PostgreSQL once
        List<Ball> missing = ballRepository.findReplayBallsRange(
                channel.matchId,
                current,
                targetSeq,
                PageRequest.of(0, Math.max(200, (int) Math.min(1000, targetSeq - current)))
        );
        for (Ball ball : missing) {
            if (ball.getSeq() <= channel.contiguousBroadcastSeq.get()) {
                continue;
            }
            String json = serializeBall(BallResponse.from(ball));
            channel.contiguousBroadcastSeq.set(ball.getSeq());
            broadcastJson(channel, ball.getSeq(), json);
        }
    }

    private void broadcastJson(MatchChannel channel, long seq, String json) {
        Set<String> sessionIds = Set.copyOf(channel.sessions.keySet());
        for (String id : sessionIds) {
            WebSocketSessionClient client = channel.sessions.get(id);
            if (client != null) {
                client.enqueueLive(seq, json);
            }
        }
    }

    private void removeClient(MatchChannel channel, String sessionId) {
        WebSocketSessionClient removed = channel.sessions.remove(sessionId);
        if (removed != null) {
            metrics.decrementConnections();
        }
    }

    private String serializeBall(BallResponse ball) {
        return serializeObject(ball);
    }

    private String serializeObject(Object payload) {
        try {
            return objectMapper.writeValueAsString(payload);
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Failed to serialize WebSocket payload", ex);
        }
    }

    private static final class MatchChannel {
        final String matchId;
        final ConcurrentHashMap<String, WebSocketSessionClient> sessions = new ConcurrentHashMap<>();
        final AtomicLong contiguousBroadcastSeq = new AtomicLong(-1L);
        final Object dispatchLock = new Object();

        MatchChannel(String matchId) {
            this.matchId = matchId;
        }
    }
}
