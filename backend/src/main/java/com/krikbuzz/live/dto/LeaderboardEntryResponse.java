package com.krikbuzz.live.dto;

import java.util.UUID;

public record LeaderboardEntryResponse(
        int rank,
        UUID userId,
        String name,
        int totalPoints,
        int predictionsCount,
        int correctPredictions
) {
}
