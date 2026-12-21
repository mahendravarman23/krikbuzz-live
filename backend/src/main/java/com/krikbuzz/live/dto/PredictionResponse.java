package com.krikbuzz.live.dto;

import com.krikbuzz.live.entity.Prediction;
import com.krikbuzz.live.entity.PredictionStatus;

import java.time.Instant;
import java.util.UUID;

public record PredictionResponse(
        UUID id,
        String matchId,
        int cycle,
        int innings,
        int over,
        String bucket,
        PredictionStatus status,
        Integer actualRuns,
        Integer awardedPoints,
        Instant createdAt
) {
    public static PredictionResponse from(Prediction prediction) {
        return new PredictionResponse(
                prediction.getId(),
                prediction.getMatch().getId(),
                prediction.getMatchCycle().getCycleNumber(),
                prediction.getInnings().getInningsNumber(),
                prediction.getOverNumber(),
                prediction.getBucket().getDbValue(),
                prediction.getStatus(),
                prediction.getActualRuns(),
                prediction.getAwardedPoints(),
                prediction.getCreatedAt()
        );
    }
}
