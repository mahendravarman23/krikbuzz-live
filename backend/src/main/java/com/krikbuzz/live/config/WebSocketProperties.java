package com.krikbuzz.live.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration for the single-instance native WebSocket hub.
 */
@ConfigurationProperties(prefix = "app.websocket")
public record WebSocketProperties(
        int outboundQueueCapacity,
        int replayBatchSize,
        int sendTimeLimitMs,
        int maxTextMessageBufferSize,
        int writerThreads
) {
    public int effectiveQueueCapacity() {
        return outboundQueueCapacity > 0 ? outboundQueueCapacity : 256;
    }

    public int effectiveReplayBatchSize() {
        return replayBatchSize > 0 ? replayBatchSize : 200;
    }

    public int effectiveSendTimeLimitMs() {
        return sendTimeLimitMs > 0 ? sendTimeLimitMs : 2000;
    }

    public int effectiveMaxBufferSize() {
        return maxTextMessageBufferSize > 0 ? maxTextMessageBufferSize : 65536;
    }

    public int effectiveWriterThreads() {
        return writerThreads > 0 ? writerThreads : 8;
    }
}
