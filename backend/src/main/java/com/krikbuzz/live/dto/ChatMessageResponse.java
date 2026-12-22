package com.krikbuzz.live.dto;

import com.krikbuzz.live.entity.ChatMessage;

import java.time.Instant;
import java.util.UUID;

/**
 * Sanitized chat message DTO used for REST responses and WebSocket "chat" broadcasts.
 */
public record ChatMessageResponse(
        String type,
        UUID id,
        String matchId,
        UUID userId,
        String name,
        String text,
        Instant createdAt
) {
    public static ChatMessageResponse from(ChatMessage message) {
        return new ChatMessageResponse(
                "chat",
                message.getId(),
                message.getMatch().getId(),
                message.getUser().getId(),
                message.getUser().getName(),
                message.getText(),
                message.getCreatedAt()
        );
    }
}
