package com.krikbuzz.live.dto;

import java.util.List;

/**
 * Top-level contract for GET /api/matches/:id/balls?since=<seq>.
 */
public record BallReplayResponse(
        List<BallResponse> balls
) {
}
