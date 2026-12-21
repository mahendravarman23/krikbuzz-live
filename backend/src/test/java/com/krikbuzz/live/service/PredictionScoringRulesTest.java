package com.krikbuzz.live.service;

import com.krikbuzz.live.entity.PredictionBucket;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class PredictionScoringRulesTest {

    private final PredictionScoringRules rules = new PredictionScoringRules();

    @Test
    void mapsRunsToExactBucketBoundaries() {
        assertThat(rules.bucketForRuns(0)).isEqualTo(PredictionBucket.ZERO_TO_FIVE);
        assertThat(rules.bucketForRuns(5)).isEqualTo(PredictionBucket.ZERO_TO_FIVE);
        assertThat(rules.bucketForRuns(6)).isEqualTo(PredictionBucket.SIX_TO_TEN);
        assertThat(rules.bucketForRuns(10)).isEqualTo(PredictionBucket.SIX_TO_TEN);
        assertThat(rules.bucketForRuns(11)).isEqualTo(PredictionBucket.ELEVEN_PLUS);
        assertThat(rules.bucketForRuns(36)).isEqualTo(PredictionBucket.ELEVEN_PLUS);
    }

    @Test
    void calculatesExactAdjacentAndNonAdjacentPoints() {
        assertThat(rules.calculatePoints(PredictionBucket.ZERO_TO_FIVE, 4)).isEqualTo(10);
        assertThat(rules.calculatePoints(PredictionBucket.SIX_TO_TEN, 4)).isEqualTo(3);
        assertThat(rules.calculatePoints(PredictionBucket.ELEVEN_PLUS, 4)).isEqualTo(0);

        assertThat(rules.calculatePoints(PredictionBucket.SIX_TO_TEN, 9)).isEqualTo(10);
        assertThat(rules.calculatePoints(PredictionBucket.ZERO_TO_FIVE, 9)).isEqualTo(3);
        assertThat(rules.calculatePoints(PredictionBucket.ELEVEN_PLUS, 9)).isEqualTo(3);

        assertThat(rules.calculatePoints(PredictionBucket.ELEVEN_PLUS, 12)).isEqualTo(10);
        assertThat(rules.calculatePoints(PredictionBucket.SIX_TO_TEN, 12)).isEqualTo(3);
        assertThat(rules.calculatePoints(PredictionBucket.ZERO_TO_FIVE, 12)).isEqualTo(0);
    }

    @Test
    void rejectsInvalidBucketStringsAndNegativeRuns() {
        assertThatThrownBy(() -> PredictionBucket.fromDbValue("invalid"))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> rules.bucketForRuns(-1))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
