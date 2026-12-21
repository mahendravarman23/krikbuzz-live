package com.krikbuzz.live.dto;

import java.util.List;

public record LeaderboardResponse(
        String matchId,
        int limit,
        List<LeaderboardEntryResponse> leaderboard,
        LeaderboardEntryResponse currentUserEntry
) {
}
