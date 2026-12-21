package com.krikbuzz.live.simulator;

import com.krikbuzz.live.dto.BallResponse;
import com.krikbuzz.live.entity.Ball;
import com.krikbuzz.live.entity.CommentaryStatus;
import com.krikbuzz.live.entity.Innings;
import com.krikbuzz.live.entity.InningsStatus;
import com.krikbuzz.live.entity.Match;
import com.krikbuzz.live.entity.MatchCycle;
import com.krikbuzz.live.entity.MatchCycleStatus;
import com.krikbuzz.live.entity.Player;
import com.krikbuzz.live.exception.ResourceNotFoundException;
import com.krikbuzz.live.repository.BallRepository;
import com.krikbuzz.live.repository.InningsRepository;
import com.krikbuzz.live.repository.MatchCycleRepository;
import com.krikbuzz.live.repository.MatchRepository;
import com.krikbuzz.live.repository.PlayerRepository;
import com.krikbuzz.live.service.PredictionScoringService;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Transactional ball-by-ball simulation service shared by the automatic scheduler
 * and the admin POST /api/matches/:id/simulate endpoint.
 */
@Service
public class MatchSimulationService {

    private final MatchRepository matchRepository;
    private final MatchCycleRepository matchCycleRepository;
    private final InningsRepository inningsRepository;
    private final PlayerRepository playerRepository;
    private final BallRepository ballRepository;
    private final BallOutcomeGenerator outcomeGenerator;
    private final CricketRulesEngine rulesEngine;
    private final MatchLifecycleService lifecycleService;
    private final PredictionScoringService predictionScoringService;
    private final ApplicationEventPublisher eventPublisher;

    public MatchSimulationService(
            MatchRepository matchRepository,
            MatchCycleRepository matchCycleRepository,
            InningsRepository inningsRepository,
            PlayerRepository playerRepository,
            BallRepository ballRepository,
            BallOutcomeGenerator outcomeGenerator,
            CricketRulesEngine rulesEngine,
            MatchLifecycleService lifecycleService,
            PredictionScoringService predictionScoringService,
            ApplicationEventPublisher eventPublisher
    ) {
        this.matchRepository = matchRepository;
        this.matchCycleRepository = matchCycleRepository;
        this.inningsRepository = inningsRepository;
        this.playerRepository = playerRepository;
        this.ballRepository = ballRepository;
        this.outcomeGenerator = outcomeGenerator;
        this.rulesEngine = rulesEngine;
        this.lifecycleService = lifecycleService;
        this.predictionScoringService = predictionScoringService;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public BallResponse simulateNextDelivery(String matchId) {
        return simulateNextDelivery(matchId, outcomeGenerator.nextOutcome());
    }

    @Transactional
    public BallResponse simulateNextDelivery(String matchId, BallOutcome outcome) {
        Match match = matchRepository.findByIdForUpdate(matchId)
                .orElseThrow(() -> new ResourceNotFoundException("Match not found: " + matchId));

        MatchCycle activeCycle = matchCycleRepository
                .findFirstByMatchIdAndStatusOrderByCycleNumberDesc(match.getId(), MatchCycleStatus.LIVE)
                .orElseThrow(() -> new IllegalStateException("No active cycle found for match " + matchId));

        Innings activeInnings = inningsRepository
                .findFirstByMatchCycleIdAndStatusOrderByInningsNumberAsc(activeCycle.getId(), InningsStatus.IN_PROGRESS)
                .orElseThrow(() -> new IllegalStateException("No active innings found for cycle " + activeCycle.getId()));

        List<Player> battingLineup = playerRepository.findByTeamIdOrderByIdAsc(activeInnings.getBattingTeam().getId());
        List<Player> bowlingLineup = playerRepository.findByTeamIdOrderByIdAsc(activeInnings.getBowlingTeam().getId());

        Player striker = activeInnings.getStriker() != null ? activeInnings.getStriker() : battingLineup.get(0);
        Player nonStriker = activeInnings.getNonStriker() != null ? activeInnings.getNonStriker() : battingLineup.get(1);
        Player currentBowler = activeInnings.getCurrentBowler() != null
                ? activeInnings.getCurrentBowler()
                : rulesEngine.selectOpeningBowler(bowlingLineup);

        CricketRulesEngine.InningsDeliveryTransition transition = rulesEngine.applyDelivery(
                activeInnings.getTotalRuns(),
                activeInnings.getWickets(),
                activeInnings.getLegalBalls(),
                activeInnings.getCurrentOverDeliveries(),
                activeInnings.getNextBatterIndex(),
                striker,
                nonStriker,
                currentBowler,
                activeInnings.getPreviousBowler(),
                battingLineup,
                bowlingLineup,
                match.getOversPerInnings(),
                activeInnings.getTargetRuns(),
                outcome
        );

        long seq = match.allocateNextSeq();
        Instant now = Instant.now();

        if (activeInnings.getCurrentOverDeliveries() == 0) {
            predictionScoringService.lockPendingPredictions(
                    activeInnings.getId(),
                    transition.overNumber(),
                    now
            );
        }

        Ball ball = new Ball(
                UUID.randomUUID(),
                match,
                activeCycle,
                activeInnings,
                seq,
                transition.overNumber(),
                transition.deliveryNumber(),
                transition.batterAtCrease(),
                transition.nonStrikerAtCrease(),
                transition.bowlerUsed(),
                outcome.batterRuns(),
                outcome.extraRuns(),
                outcome.extraType(),
                transition.totalRuns(),
                outcome.legal(),
                outcome.wicket(),
                outcome.wicketType(),
                transition.dismissedPlayer(),
                transition.scoreAfter(),
                transition.wicketsAfter(),
                transition.legalBallsAfter(),
                CommentaryStatus.PENDING
        );
        Ball savedBall = ballRepository.save(ball);

        activeInnings.applyDeliveryState(
                transition.scoreAfter(),
                transition.wicketsAfter(),
                transition.legalBallsAfter(),
                transition.nextStriker(),
                transition.nextNonStriker(),
                transition.nextBowler(),
                transition.nextPreviousBowler(),
                transition.nextBatterIndex(),
                transition.nextOverDeliveries()
        );
        inningsRepository.save(activeInnings);

        boolean overCompleted = outcome.legal() && (transition.legalBallsAfter() % 6 == 0);
        boolean leaderboardChanged = false;
        if (overCompleted) {
            leaderboardChanged = predictionScoringService.scoreCompletedOver(
                    match,
                    activeInnings.getId(),
                    transition.overNumber(),
                    now
            );
        }

        if (transition.inningsCompleted()) {
            predictionScoringService.voidUnscoredForCompletedInnings(activeInnings.getId());
            lifecycleService.handleInningsCompletion(match, activeCycle, activeInnings, now);
        }

        matchRepository.save(match);

        BallResponse response = BallResponse.from(savedBall, leaderboardChanged);
        eventPublisher.publishEvent(new BallCommittedEvent(match.getId(), seq, response));
        return response;
    }
}
