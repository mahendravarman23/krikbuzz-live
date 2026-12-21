package com.krikbuzz.live.dto;

import com.krikbuzz.live.entity.Innings;
import com.krikbuzz.live.simulator.CricketRulesEngine;

import java.util.UUID;

public record InningsSummaryResponse(
        UUID id,
        int inningsNumber,
        TeamSummaryResponse battingTeam,
        TeamSummaryResponse bowlingTeam,
        int totalRuns,
        int wickets,
        int legalBalls,
        String overs,
        double runRate,
        Integer targetRuns,
        String status,
        String striker,
        String nonStriker,
        String currentBowler
) {
    public static InningsSummaryResponse from(Innings innings) {
        return new InningsSummaryResponse(
                innings.getId(),
                innings.getInningsNumber(),
                TeamSummaryResponse.from(innings.getBattingTeam()),
                TeamSummaryResponse.from(innings.getBowlingTeam()),
                innings.getTotalRuns(),
                innings.getWickets(),
                innings.getLegalBalls(),
                CricketRulesEngine.formatOvers(innings.getLegalBalls()),
                CricketRulesEngine.calculateRunRate(innings.getTotalRuns(), innings.getLegalBalls()),
                innings.getTargetRuns(),
                innings.getStatus().name(),
                innings.getStriker() != null ? innings.getStriker().getName() : null,
                innings.getNonStriker() != null ? innings.getNonStriker().getName() : null,
                innings.getCurrentBowler() != null ? innings.getCurrentBowler().getName() : null
        );
    }
}
