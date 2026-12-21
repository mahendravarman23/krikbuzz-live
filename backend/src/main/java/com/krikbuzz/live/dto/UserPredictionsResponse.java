package com.krikbuzz.live.dto;

import java.util.List;

public record UserPredictionsResponse(
        String matchId,
        int currentCycle,
        Integer currentInnings,
        Integer currentOver,
        boolean currentOverStarted,
        Integer openOver,
        List<PredictionResponse> predictions
) {
}
