package com.krikbuzz.live.websocket;

import com.krikbuzz.live.dto.ChatMessageResponse;

/**
 * Domain event published inside ChatService transaction and dispatched AFTER_COMMIT.
 */
public record ChatCommittedEvent(
        String matchId,
        ChatMessageResponse message
) {
}
