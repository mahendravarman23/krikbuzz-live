package com.krikbuzz.live.websocket;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;

import java.io.IOException;
import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Per-session serialized WebSocket writer with bounded outbound queue and
 * race-condition-free REPLAYING -> LIVE handover.
 */
public class WebSocketSessionClient {

    private static final Logger log = LoggerFactory.getLogger(WebSocketSessionClient.class);
    private static final int MAX_REPLAY_BUFFER = 512;

    public enum Mode {
        REPLAYING,
        LIVE,
        CLOSED
    }

    public record SequencedPayload(long seq, String json) {
    }

    private final String matchId;
    private final WebSocketSession rawSession;
    private final ConcurrentWebSocketSessionDecorator safeSession;
    private final ArrayBlockingQueue<String> outboundQueue;
    private final ExecutorService writerExecutor;
    private final WebSocketMetrics metrics;
    private final Runnable onCloseCallback;

    private final Object stateLock = new Object();
    private final Deque<SequencedPayload> replayBuffer = new ArrayDeque<>();
    private final AtomicBoolean draining = new AtomicBoolean(false);

    private Mode mode = Mode.REPLAYING;
    private long lastEnqueuedSeq;

    public WebSocketSessionClient(
            String matchId,
            WebSocketSession rawSession,
            long sinceSeq,
            int queueCapacity,
            int sendTimeLimitMs,
            int bufferSizeLimitBytes,
            ExecutorService writerExecutor,
            WebSocketMetrics metrics,
            Runnable onCloseCallback
    ) {
        this.matchId = matchId;
        this.rawSession = rawSession;
        this.safeSession = new ConcurrentWebSocketSessionDecorator(
                rawSession,
                sendTimeLimitMs,
                bufferSizeLimitBytes
        );
        this.outboundQueue = new ArrayBlockingQueue<>(queueCapacity);
        this.lastEnqueuedSeq = sinceSeq;
        this.writerExecutor = writerExecutor;
        this.metrics = metrics;
        this.onCloseCallback = onCloseCallback;
    }

    public WebSocketSession getRawSession() {
        return rawSession;
    }

    public boolean isClosed() {
        synchronized (stateLock) {
            return mode == Mode.CLOSED || !rawSession.isOpen();
        }
    }

    /**
     * Sends a historical replay message synchronously on the session's replay worker
     * before the session transitions to LIVE mode.
     */
    public boolean sendReplayMessage(long seq, String json) {
        synchronized (stateLock) {
            if (mode != Mode.REPLAYING || !rawSession.isOpen()) {
                return false;
            }
            if (seq <= lastEnqueuedSeq) {
                return true;
            }
        }

        try {
            safeSession.sendMessage(new TextMessage(json));
            synchronized (stateLock) {
                if (seq > lastEnqueuedSeq) {
                    lastEnqueuedSeq = seq;
                }
            }
            metrics.incrementReplayed(1);
            return true;
        } catch (Exception ex) {
            metrics.incrementSendFailures();
            closeWithStatus(CloseStatus.SESSION_NOT_RELIABLE, "Replay send failed");
            return false;
        }
    }

    /**
     * Atomically drains any live events buffered during replay and transitions to LIVE mode.
     */
    public void finishReplayAndGoLive() {
        boolean shouldScheduleDrain = false;
        synchronized (stateLock) {
            if (mode != Mode.REPLAYING || !rawSession.isOpen()) {
                return;
            }
            List<SequencedPayload> buffered = replayBuffer.stream()
                    .filter(p -> p.seq() > lastEnqueuedSeq)
                    .sorted(Comparator.comparingLong(SequencedPayload::seq))
                    .toList();
            replayBuffer.clear();

            for (SequencedPayload item : buffered) {
                if (!outboundQueue.offer(item.json())) {
                    metrics.incrementSendFailures();
                    closeWithStatusLocked(CloseStatus.POLICY_VIOLATION, "Outbound queue overflow during handover");
                    return;
                }
                lastEnqueuedSeq = item.seq();
                shouldScheduleDrain = true;
            }
            mode = Mode.LIVE;
        }

        if (shouldScheduleDrain) {
            scheduleDrain();
        }
    }

    /**
     * Enqueues a committed live event. Buffers while REPLAYING; queues and schedules
     * serialized write when LIVE. Never blocks the dispatcher.
     */
    public void enqueueLive(long seq, String json) {
        boolean shouldScheduleDrain = false;
        synchronized (stateLock) {
            if (mode == Mode.CLOSED || !rawSession.isOpen()) {
                return;
            }
            if (seq <= lastEnqueuedSeq) {
                return;
            }
            if (mode == Mode.REPLAYING) {
                if (replayBuffer.size() >= MAX_REPLAY_BUFFER) {
                    metrics.incrementSendFailures();
                    closeWithStatusLocked(CloseStatus.POLICY_VIOLATION, "Replay buffer overflow");
                    return;
                }
                replayBuffer.addLast(new SequencedPayload(seq, json));
                return;
            }

            if (!outboundQueue.offer(json)) {
                metrics.incrementSendFailures();
                closeWithStatusLocked(CloseStatus.POLICY_VIOLATION, "Slow consumer outbound queue overflow");
                return;
            }
            lastEnqueuedSeq = seq;
            shouldScheduleDrain = true;
        }

        if (shouldScheduleDrain) {
            scheduleDrain();
        }
    }

    /**
     * Enqueues a committed chat message for LIVE sessions without affecting ball seq.
     */
    public void enqueueChat(String json) {
        boolean shouldScheduleDrain = false;
        synchronized (stateLock) {
            if (mode != Mode.LIVE || !rawSession.isOpen()) {
                return;
            }
            if (!outboundQueue.offer(json)) {
                metrics.incrementSendFailures();
                closeWithStatusLocked(CloseStatus.POLICY_VIOLATION, "Slow consumer outbound queue overflow");
                return;
            }
            shouldScheduleDrain = true;
        }
        if (shouldScheduleDrain) {
            scheduleDrain();
        }
    }

    private void scheduleDrain() {
        if (draining.compareAndSet(false, true)) {
            writerExecutor.execute(this::drainQueue);
        }
    }

    private void drainQueue() {
        try {
            while (!isClosed()) {
                String payload = outboundQueue.poll();
                if (payload == null) {
                    break;
                }
                try {
                    safeSession.sendMessage(new TextMessage(payload));
                    metrics.incrementBroadcasts();
                } catch (Exception ex) {
                    metrics.incrementSendFailures();
                    closeWithStatus(CloseStatus.SESSION_NOT_RELIABLE, "WebSocket send failed");
                    return;
                }
            }
        } finally {
            draining.set(false);
            if (!outboundQueue.isEmpty() && !isClosed()) {
                scheduleDrain();
            }
        }
    }

    public void closeWithStatus(CloseStatus status, String reason) {
        synchronized (stateLock) {
            closeWithStatusLocked(status, reason);
        }
    }

    private void closeWithStatusLocked(CloseStatus status, String reason) {
        if (mode == Mode.CLOSED) {
            return;
        }
        mode = Mode.CLOSED;
        replayBuffer.clear();
        outboundQueue.clear();
        onCloseCallback.run();
        try {
            if (rawSession.isOpen()) {
                rawSession.close(status);
            }
        } catch (IOException ex) {
            log.debug("Failed closing WebSocket session for match {}: {}", matchId, reason);
        }
    }
}
