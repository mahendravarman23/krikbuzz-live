package com.krikbuzz.live.dto;

import java.util.List;

public record ChatHistoryResponse(
        String matchId,
        List<ChatMessageResponse> messages
) {
}
