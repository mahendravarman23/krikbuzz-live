package com.krikbuzz.live.dto;

import java.util.UUID;

public record BowlerStatsResponse(
        UUID playerId,
        String name,
        String overs,
        int legalBalls,
        int runsConceded,
        int wickets,
        double economyRate,
        boolean currentBowler
) {
}
