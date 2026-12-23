package com.krikbuzz.live.websocket;

import com.krikbuzz.live.dto.AiInningsSummaryResponse;

/**
 * Published after an innings summary is committed to PostgreSQL.
 */
public record InningsSummaryUpdatedEvent(
        String matchId,
        AiInningsSummaryResponse summary
) {
}
