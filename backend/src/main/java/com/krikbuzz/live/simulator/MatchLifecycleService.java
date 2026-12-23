package com.krikbuzz.live.simulator;

import com.krikbuzz.live.entity.Innings;
import com.krikbuzz.live.entity.InningsStatus;
import com.krikbuzz.live.entity.Match;
import com.krikbuzz.live.entity.MatchCycle;
import com.krikbuzz.live.entity.MatchCycleStatus;
import com.krikbuzz.live.entity.Player;
import com.krikbuzz.live.entity.Team;
import com.krikbuzz.live.repository.InningsRepository;
import com.krikbuzz.live.repository.MatchCycleRepository;
import com.krikbuzz.live.repository.PlayerRepository;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Handles innings completion and continuous demo match cycle transitions
 * within the caller's active database transaction.
 */
@Service
public class MatchLifecycleService {

    private final InningsRepository inningsRepository;
    private final MatchCycleRepository matchCycleRepository;
    private final PlayerRepository playerRepository;
    private final CricketRulesEngine rulesEngine;
    private final ApplicationEventPublisher eventPublisher;

    public MatchLifecycleService(
            InningsRepository inningsRepository,
            MatchCycleRepository matchCycleRepository,
            PlayerRepository playerRepository,
            CricketRulesEngine rulesEngine,
            ApplicationEventPublisher eventPublisher
    ) {
        this.inningsRepository = inningsRepository;
        this.matchCycleRepository = matchCycleRepository;
        this.playerRepository = playerRepository;
        this.rulesEngine = rulesEngine;
        this.eventPublisher = eventPublisher;
    }

    public void handleInningsCompletion(Match match, MatchCycle cycle, Innings completedInnings, Instant now) {
        completedInnings.complete(now);
        inningsRepository.save(completedInnings);
        eventPublisher.publishEvent(new InningsCompletedEvent(
                match.getId(),
                cycle.getId(),
                completedInnings.getId(),
                cycle.getCycleNumber(),
                completedInnings.getInningsNumber()
        ));

        if (completedInnings.getInningsNumber() == 1) {
            startSecondInnings(cycle, completedInnings, now);
            return;
        }

        completeCycleAndStartNext(match, cycle, completedInnings, now);
    }

    private void startSecondInnings(MatchCycle cycle, Innings firstInnings, Instant now) {
        Team secondBatting = firstInnings.getBowlingTeam();
        Team secondBowling = firstInnings.getBattingTeam();

        List<Player> battingLineup = playerRepository.findByTeamIdOrderByIdAsc(secondBatting.getId());
        List<Player> bowlingLineup = playerRepository.findByTeamIdOrderByIdAsc(secondBowling.getId());

        Innings secondInnings = new Innings(
                UUID.randomUUID(),
                cycle,
                2,
                secondBatting,
                secondBowling,
                InningsStatus.IN_PROGRESS
        );
        secondInnings.initializeOpeners(
                battingLineup.get(0),
                battingLineup.get(1),
                rulesEngine.selectOpeningBowler(bowlingLineup),
                firstInnings.getTotalRuns() + 1,
                now
        );
        inningsRepository.save(secondInnings);
    }

    private void completeCycleAndStartNext(Match match, MatchCycle completedCycle, Innings secondInnings, Instant now) {
        Innings firstInnings = inningsRepository
                .findByMatchCycleIdAndInningsNumber(completedCycle.getId(), 1)
                .orElseThrow(() -> new IllegalStateException("First innings missing for cycle " + completedCycle.getId()));

        CricketRulesEngine.MatchResult result = rulesEngine.determineMatchResult(
                firstInnings.getBattingTeam(),
                secondInnings.getBattingTeam(),
                firstInnings.getTotalRuns(),
                secondInnings.getTotalRuns(),
                secondInnings.getWickets()
        );
        completedCycle.complete(result.winner(), result.summary(), now);
        matchCycleRepository.save(completedCycle);

        int nextCycleNumber = match.getCurrentCycle() + 1;
        match.advanceCycle(nextCycleNumber);

        MatchCycle nextCycle = new MatchCycle(
                UUID.randomUUID(),
                match,
                nextCycleNumber,
                MatchCycleStatus.LIVE
        );
        matchCycleRepository.save(nextCycle);

        Team firstBatting = match.getTeamA();
        Team firstBowling = match.getTeamB();
        List<Player> battingLineup = playerRepository.findByTeamIdOrderByIdAsc(firstBatting.getId());
        List<Player> bowlingLineup = playerRepository.findByTeamIdOrderByIdAsc(firstBowling.getId());

        Innings nextFirstInnings = new Innings(
                UUID.randomUUID(),
                nextCycle,
                1,
                firstBatting,
                firstBowling,
                InningsStatus.IN_PROGRESS
        );
        nextFirstInnings.initializeOpeners(
                battingLineup.get(0),
                battingLineup.get(1),
                rulesEngine.selectOpeningBowler(bowlingLineup),
                null,
                now
        );
        inningsRepository.save(nextFirstInnings);
    }
}
