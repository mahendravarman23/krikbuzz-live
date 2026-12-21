package com.krikbuzz.live.dto;

public record MatchSummaryResponse(
        String id,
        String title,
        String status,
        int currentCycle,
        long lastSeq,
        int oversPerInnings,
        TeamSummaryResponse teamA,
        TeamSummaryResponse teamB,
        InningsSummaryResponse currentInnings
) {
}
