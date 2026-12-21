package com.krikbuzz.live.dto;

import java.util.UUID;

public record BatterStatsResponse(
        UUID playerId,
        String name,
        int runs,
        int ballsFaced,
        int fours,
        int sixes,
        double strikeRate,
        boolean dismissed,
        boolean onStrike
) {
}
