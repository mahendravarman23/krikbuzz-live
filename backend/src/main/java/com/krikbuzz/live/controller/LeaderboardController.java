package com.krikbuzz.live.controller;

import com.krikbuzz.live.dto.LeaderboardResponse;
import com.krikbuzz.live.security.AuthenticatedUser;
import com.krikbuzz.live.service.LeaderboardService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

/**
 * Public leaderboard endpoint for a match.
 */
@RestController
@RequestMapping("/api/matches/{id}/leaderboard")
public class LeaderboardController {

    private final LeaderboardService leaderboardService;

    public LeaderboardController(LeaderboardService leaderboardService) {
        this.leaderboardService = leaderboardService;
    }

    @GetMapping
    public ResponseEntity<LeaderboardResponse> getLeaderboard(
            @PathVariable("id") String matchId,
            @AuthenticationPrincipal AuthenticatedUser principal
    ) {
        UUID userId = principal != null ? principal.getId() : null;
        return ResponseEntity.ok(leaderboardService.getLeaderboard(matchId, userId));
    }
}
