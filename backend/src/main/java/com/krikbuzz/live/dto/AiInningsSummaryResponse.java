package com.krikbuzz.live.dto;

import com.krikbuzz.live.entity.InningsSummary;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Grounded AI (or honest deterministic fallback) innings summary DTO.
 */
public record AiInningsSummaryResponse(
        String type,
        UUID id,
        String matchId,
        int cycle,
        int innings,
        String battingTeamShort,
        int totalRuns,
        int wickets,
        String overs,
        List<String> highlights,
        InningsSummary.SummarySource source,
        Instant createdAt
) {
}
