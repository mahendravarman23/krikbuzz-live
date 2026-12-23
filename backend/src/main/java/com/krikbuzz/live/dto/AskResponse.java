package com.krikbuzz.live.dto;

/**
 * Grounded response for POST /api/matches/:id/ask.
 */
public record AskResponse(
        String answer,
        boolean grounded,
        int cycle,
        long asOfSeq,
        String source,
        String intent
) {
}
