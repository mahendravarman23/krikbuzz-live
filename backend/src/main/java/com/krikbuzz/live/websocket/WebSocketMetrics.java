package com.krikbuzz.live.websocket;

import org.springframework.stereotype.Component;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Operational WebSocket metrics (never exposed as fake viewer counts).
 */
@Component
public class WebSocketMetrics {

    private final AtomicInteger activeConnections = new AtomicInteger(0);
    private final AtomicLong replayedBalls = new AtomicLong(0);
    private final AtomicLong broadcastMessages = new AtomicLong(0);
    private final AtomicLong sendFailures = new AtomicLong(0);

    public void incrementConnections() {
        activeConnections.incrementAndGet();
    }

    public void decrementConnections() {
        activeConnections.updateAndGet(v -> Math.max(0, v - 1));
    }

    public void incrementReplayed(long count) {
        replayedBalls.addAndGet(count);
    }

    public void incrementBroadcasts() {
        broadcastMessages.incrementAndGet();
    }

    public void incrementSendFailures() {
        sendFailures.incrementAndGet();
    }

    public int getActiveConnections() {
        return activeConnections.get();
    }

    public long getReplayedBalls() {
        return replayedBalls.get();
    }

    public long getBroadcastMessages() {
        return broadcastMessages.get();
    }

    public long getSendFailures() {
        return sendFailures.get();
    }
}
