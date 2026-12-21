package com.krikbuzz.live.service;

import com.krikbuzz.live.dto.CreatePredictionRequest;
import com.krikbuzz.live.dto.PredictionResponse;
import com.krikbuzz.live.dto.UserPredictionsResponse;
import com.krikbuzz.live.entity.Innings;
import com.krikbuzz.live.entity.InningsStatus;
import com.krikbuzz.live.entity.Match;
import com.krikbuzz.live.entity.MatchCycle;
import com.krikbuzz.live.entity.MatchCycleStatus;
import com.krikbuzz.live.entity.Prediction;
import com.krikbuzz.live.entity.PredictionBucket;
import com.krikbuzz.live.entity.User;
import com.krikbuzz.live.exception.PredictionConflictException;
import com.krikbuzz.live.exception.ResourceNotFoundException;
import com.krikbuzz.live.repository.InningsRepository;
import com.krikbuzz.live.repository.MatchCycleRepository;
import com.krikbuzz.live.repository.MatchRepository;
import com.krikbuzz.live.repository.PredictionRepository;
import com.krikbuzz.live.repository.UserRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

/**
 * Handles over-prediction submission, prediction-window eligibility, and user history.
 */
@Service
public class PredictionService {

    private final MatchRepository matchRepository;
    private final MatchCycleRepository matchCycleRepository;
    private final InningsRepository inningsRepository;
    private final PredictionRepository predictionRepository;
    private final UserRepository userRepository;

    public PredictionService(
            MatchRepository matchRepository,
            MatchCycleRepository matchCycleRepository,
            InningsRepository inningsRepository,
            PredictionRepository predictionRepository,
            UserRepository userRepository
    ) {
        this.matchRepository = matchRepository;
        this.matchCycleRepository = matchCycleRepository;
        this.inningsRepository = inningsRepository;
        this.predictionRepository = predictionRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    public PredictionResponse submitPrediction(String matchId, UUID userId, CreatePredictionRequest request) {
        PredictionBucket bucket = PredictionBucket.fromDbValue(request.bucket().trim());

        // Acquire the same match write lock as MatchSimulationService to serialize prediction vs. first delivery
        Match match = matchRepository.findByIdForUpdate(matchId)
                .orElseThrow(() -> new ResourceNotFoundException("Match not found: " + matchId));

        if (request.expectedCycle() != null && request.expectedCycle() != match.getCurrentCycle()) {
            throw new PredictionConflictException("Match cycle has already advanced");
        }

        MatchCycle activeCycle = matchCycleRepository
                .findFirstByMatchIdAndStatusOrderByCycleNumberDesc(match.getId(), MatchCycleStatus.LIVE)
                .orElseThrow(() -> new PredictionConflictException("No active match cycle available"));

        Innings targetInnings = inningsRepository
                .findByMatchCycleIdAndInningsNumber(activeCycle.getId(), request.innings())
                .orElseThrow(() -> new PredictionConflictException("Requested innings is not active yet"));

        if (targetInnings.getStatus() != InningsStatus.IN_PROGRESS) {
            throw new PredictionConflictException("Requested innings is not open for predictions");
        }

        Integer openOver = computeOpenOver(targetInnings, match.getOversPerInnings());
        if (openOver == null || request.over() != openOver) {
            throw new PredictionConflictException(
                    openOver == null
                            ? "Prediction window is closed for this innings"
                            : "Over " + request.over() + " is not open; currently open over is " + openOver
            );
        }

        if (predictionRepository.findByUserIdAndInningsIdAndOverNumber(userId, targetInnings.getId(), request.over()).isPresent()) {
            throw new PredictionConflictException("You have already predicted over " + request.over());
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Prediction prediction = new Prediction(
                UUID.randomUUID(),
                user,
                match,
                activeCycle,
                targetInnings,
                request.over(),
                bucket
        );

        try {
            Prediction saved = predictionRepository.saveAndFlush(prediction);
            return PredictionResponse.from(saved);
        } catch (DataIntegrityViolationException ex) {
            throw new PredictionConflictException("Duplicate prediction for this over");
        }
    }

    @Transactional(readOnly = true)
    public UserPredictionsResponse getUserPredictions(String matchId, UUID userId) {
        Match match = matchRepository.findById(matchId)
                .orElseThrow(() -> new ResourceNotFoundException("Match not found: " + matchId));

        MatchCycle activeCycle = matchCycleRepository
                .findFirstByMatchIdAndStatusOrderByCycleNumberDesc(match.getId(), MatchCycleStatus.LIVE)
                .orElse(null);

        Innings activeInnings = activeCycle != null
                ? inningsRepository.findFirstByMatchCycleIdAndStatusOrderByInningsNumberAsc(
                        activeCycle.getId(), InningsStatus.IN_PROGRESS
                ).orElse(null)
                : null;

        Integer currentInningsNum = activeInnings != null ? activeInnings.getInningsNumber() : null;
        Integer currentOver = activeInnings != null ? (activeInnings.getLegalBalls() / 6) + 1 : null;
        boolean currentOverStarted = activeInnings != null && activeInnings.getCurrentOverDeliveries() > 0;
        Integer openOver = activeInnings != null ? computeOpenOver(activeInnings, match.getOversPerInnings()) : null;

        List<PredictionResponse> recent = predictionRepository
                .findRecentByMatchAndUser(matchId, userId, PageRequest.of(0, 20))
                .stream()
                .map(PredictionResponse::from)
                .toList();

        return new UserPredictionsResponse(
                match.getId(),
                match.getCurrentCycle(),
                currentInningsNum,
                currentOver,
                currentOverStarted,
                openOver,
                recent
        );
    }

    public static Integer computeOpenOver(Innings innings, int oversPerInnings) {
        if (innings.getStatus() != InningsStatus.IN_PROGRESS) {
            return null;
        }
        int currentOver = (innings.getLegalBalls() / 6) + 1;
        if (currentOver > oversPerInnings) {
            return null;
        }
        if (innings.getCurrentOverDeliveries() == 0) {
            return currentOver;
        }
        int nextOver = currentOver + 1;
        return nextOver <= oversPerInnings ? nextOver : null;
    }
}
