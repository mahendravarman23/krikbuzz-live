package com.krikbuzz.live.service;

import com.krikbuzz.live.entity.PredictionBucket;
import org.springframework.stereotype.Component;

/**
 * Pure, deterministic over-run bucket and points scoring rules.
 */
@Component
public class PredictionScoringRules {

    public PredictionBucket bucketForRuns(int totalOverRuns) {
        if (totalOverRuns < 0) {
            throw new IllegalArgumentException("Over runs cannot be negative");
        }
        if (totalOverRuns <= 5) {
            return PredictionBucket.ZERO_TO_FIVE;
        }
        if (totalOverRuns <= 10) {
            return PredictionBucket.SIX_TO_TEN;
        }
        return PredictionBucket.ELEVEN_PLUS;
    }

    public int calculatePoints(PredictionBucket predicted, int actualOverRuns) {
        if (predicted == null) {
            throw new IllegalArgumentException("Predicted bucket is required");
        }
        PredictionBucket actual = bucketForRuns(actualOverRuns);
        int diff = Math.abs(predicted.ordinal() - actual.ordinal());
        if (diff == 0) {
            return 10;
        }
        if (diff == 1) {
            return 3;
        }
        return 0;
    }
}
