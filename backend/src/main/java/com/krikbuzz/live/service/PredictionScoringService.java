package com.krikbuzz.live.service;

import com.krikbuzz.live.entity.Ball;
import com.krikbuzz.live.entity.Leaderboard;
import com.krikbuzz.live.entity.Match;
import com.krikbuzz.live.entity.Prediction;
import com.krikbuzz.live.entity.PredictionStatus;
import com.krikbuzz.live.repository.BallRepository;
import com.krikbuzz.live.repository.LeaderboardRepository;
import com.krikbuzz.live.repository.PredictionRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Transactional prediction locking, over-completion scoring, leaderboard updates,
 * and incomplete-over voiding invoked inside MatchSimulationService's transaction.
 */
@Service
public class PredictionScoringService {

    private final PredictionRepository predictionRepository;
    private final LeaderboardRepository leaderboardRepository;
    private final BallRepository ballRepository;
    private final PredictionScoringRules scoringRules;

    public PredictionScoringService(
            PredictionRepository predictionRepository,
            LeaderboardRepository leaderboardRepository,
            BallRepository ballRepository,
            PredictionScoringRules scoringRules
    ) {
        this.predictionRepository = predictionRepository;
        this.leaderboardRepository = leaderboardRepository;
        this.ballRepository = ballRepository;
        this.scoringRules = scoringRules;
    }

    public void lockPendingPredictions(UUID inningsId, int overNumber, Instant now) {
        predictionRepository.lockPendingForOver(inningsId, overNumber, now);
    }

    /**
     * Scores all LOCKED predictions for a completed 6-legal-ball over and updates
     * cumulative leaderboard totals in the same transaction.
     *
     * @return true if at least one prediction was scored and leaderboard changed
     */
    public boolean scoreCompletedOver(Match match, UUID inningsId, int overNumber, Instant now) {
        List<Prediction> locked = predictionRepository.findWithUserByInningsIdAndOverNumberAndStatus(
                inningsId,
                overNumber,
                PredictionStatus.LOCKED
        );
        if (locked.isEmpty()) {
            return false;
        }

        List<Ball> overBalls = ballRepository.findByInningsIdAndOverNumberOrderBySeqAsc(
                inningsId,
                overNumber,
                PageRequest.of(0, 100)
        );
        int actualOverRuns = overBalls.stream().mapToInt(Ball::getTotalRuns).sum();

        for (Prediction prediction : locked) {
            int points = scoringRules.calculatePoints(prediction.getBucket(), actualOverRuns);
            prediction.markScored(actualOverRuns, points, now);

            Leaderboard entry = leaderboardRepository
                    .findByMatchIdAndUserId(match.getId(), prediction.getUser().getId())
                    .orElseGet(() -> new Leaderboard(UUID.randomUUID(), prediction.getUser(), match));
            entry.recordScoredPrediction(points);
            leaderboardRepository.save(entry);
        }
        predictionRepository.saveAll(locked);
        return true;
    }

    public void voidUnscoredForCompletedInnings(UUID inningsId) {
        predictionRepository.voidUnscoredForInnings(inningsId);
    }
}
