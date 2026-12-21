package com.krikbuzz.live.dto;

import java.util.List;

public record MatchDetailResponse(
        String id,
        String title,
        String status,
        int currentCycle,
        long lastSeq,
        int oversPerInnings,
        TeamSummaryResponse teamA,
        TeamSummaryResponse teamB,
        InningsSummaryResponse currentInnings,
        List<InningsSummaryResponse> innings,
        List<BatterStatsResponse> battingStats,
        List<BowlerStatsResponse> bowlingStats,
        String lastCycleResult
) {
}
