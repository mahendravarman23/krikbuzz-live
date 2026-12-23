package com.krikbuzz.live.ai;

import com.krikbuzz.live.dto.BatterStatsResponse;
import com.krikbuzz.live.dto.BowlerStatsResponse;
import com.krikbuzz.live.entity.Ball;
import com.krikbuzz.live.entity.ExtraType;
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
import com.krikbuzz.live.simulator.CricketRulesEngine;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Loads a consistent read-only match snapshot from PostgreSQL at a single asOfSeq
 * so Ask the Match answers never mix cycles or hold transactions open during LLM calls.
 */
@Component
public class AskSnapshotLoader {

    private final MatchRepository matchRepository;
    private final MatchCycleRepository matchCycleRepository;
    private final InningsRepository inningsRepository;
    private final BallRepository ballRepository;

    public AskSnapshotLoader(
            MatchRepository matchRepository,
            MatchCycleRepository matchCycleRepository,
            InningsRepository inningsRepository,
            BallRepository ballRepository
    ) {
        this.matchRepository = matchRepository;
        this.matchCycleRepository = matchCycleRepository;
        this.inningsRepository = inningsRepository;
        this.ballRepository = ballRepository;
    }

    @Transactional(readOnly = true)
    public MatchSnapshot loadSnapshot(String matchId, AskScope scope) {
        Match match = matchRepository.findByIdWithTeams(matchId)
                .orElseThrow(() -> new ResourceNotFoundException("Match not found: " + matchId));

        long asOfSeq = match.getLastSeq();
        int currentCycleNumber = match.getCurrentCycle();

        MatchCycle targetCycle;
        if (scope == AskScope.PREVIOUS_MATCH) {
            if (currentCycleNumber <= 1) {
                return new MatchSnapshot(
                        match.getId(),
                        match.getTitle(),
                        match.getOversPerInnings(),
                        currentCycleNumber,
                        asOfSeq,
                        null,
                        null,
                        List.of(),
                        List.of(),
                        List.of(),
                        List.of(),
                        null
                );
            }
            targetCycle = matchCycleRepository
                    .findByMatchIdAndCycleNumber(match.getId(), currentCycleNumber - 1)
                    .orElse(null);
        } else {
            targetCycle = matchCycleRepository
                    .findFirstByMatchIdAndStatusOrderByCycleNumberDesc(match.getId(), MatchCycleStatus.LIVE)
                    .orElse(null);
        }

        if (targetCycle == null) {
            return new MatchSnapshot(
                    match.getId(),
                    match.getTitle(),
                    match.getOversPerInnings(),
                    currentCycleNumber,
                    asOfSeq,
                    null,
                    null,
                    List.of(),
                    List.of(),
                    List.of(),
                    List.of(),
                    null
            );
        }

        List<Innings> cycleInnings = inningsRepository
                .findByMatchCycleIdWithDetailsOrderByInningsNumberAsc(targetCycle.getId());

        Innings currentInnings = cycleInnings.stream()
                .filter(i -> i.getStatus() == InningsStatus.IN_PROGRESS)
                .findFirst()
                .orElse(cycleInnings.isEmpty() ? null : cycleInnings.get(cycleInnings.size() - 1));

        List<Innings> scopedInnings = (scope == AskScope.CURRENT_INNINGS && currentInnings != null)
                ? List.of(currentInnings)
                : cycleInnings;

        List<Ball> scopedBalls = new ArrayList<>();
        for (Innings inn : scopedInnings) {
            scopedBalls.addAll(ballRepository.findByInningsIdWithPlayersOrderBySeqAsc(inn.getId()));
        }

        List<BatterStatsResponse> battingStats = aggregateBattingStats(currentInnings, scopedBalls);
        List<BowlerStatsResponse> bowlingStats = aggregateBowlingStats(currentInnings, scopedBalls);

        String previousCycleResult = null;
        if (currentCycleNumber > 1) {
            previousCycleResult = matchCycleRepository
                    .findByMatchIdAndCycleNumber(match.getId(), currentCycleNumber - 1)
                    .map(MatchCycle::getResultSummary)
                    .orElse(null);
        }

        List<InningsSnapshot> inningsSnapshots = cycleInnings.stream()
                .map(i -> new InningsSnapshot(
                        i.getInningsNumber(),
                        i.getBattingTeam().getName(),
                        i.getBattingTeam().getShortName(),
                        i.getBowlingTeam().getName(),
                        i.getBowlingTeam().getShortName(),
                        i.getTotalRuns(),
                        i.getWickets(),
                        i.getLegalBalls(),
                        CricketRulesEngine.formatOvers(i.getLegalBalls()),
                        CricketRulesEngine.calculateRunRate(i.getTotalRuns(), i.getLegalBalls()),
                        i.getTargetRuns(),
                        i.getStatus(),
                        i.getStriker() != null ? i.getStriker().getName() : null,
                        i.getNonStriker() != null ? i.getNonStriker().getName() : null,
                        i.getCurrentBowler() != null ? i.getCurrentBowler().getName() : null
                ))
                .toList();

        InningsSnapshot activeInningsSnapshot = currentInnings != null
                ? inningsSnapshots.stream()
                        .filter(s -> s.inningsNumber() == currentInnings.getInningsNumber())
                        .findFirst()
                        .orElse(null)
                : null;

        List<BallSummary> ballSummaries = scopedBalls.stream()
                .map(b -> new BallSummary(
                        b.getSeq(),
                        b.getInnings().getInningsNumber(),
                        b.getOverNumber(),
                        b.getDeliveryNumber(),
                        CricketRulesEngine.formatOvers(b.getLegalBallsAfter()),
                        b.getBatter().getName(),
                        b.getBowler().getName(),
                        b.getBatterRuns(),
                        b.getExtraRuns(),
                        b.getExtraType(),
                        b.getTotalRuns(),
                        b.isWicket(),
                        b.getWicketType() != null ? b.getWicketType().name() : null,
                        b.getScoreAfter(),
                        b.getWicketsAfter()
                ))
                .toList();

        return new MatchSnapshot(
                match.getId(),
                match.getTitle(),
                match.getOversPerInnings(),
                targetCycle.getCycleNumber(),
                asOfSeq,
                targetCycle.getResultSummary(),
                activeInningsSnapshot,
                inningsSnapshots,
                battingStats,
                bowlingStats,
                ballSummaries,
                previousCycleResult
        );
    }

    private List<BatterStatsResponse> aggregateBattingStats(Innings currentInnings, List<Ball> balls) {
        Map<UUID, BatterAccumulator> map = new LinkedHashMap<>();
        if (currentInnings != null) {
            if (currentInnings.getStriker() != null) {
                map.putIfAbsent(currentInnings.getStriker().getId(), new BatterAccumulator(currentInnings.getStriker()));
            }
            if (currentInnings.getNonStriker() != null) {
                map.putIfAbsent(currentInnings.getNonStriker().getId(), new BatterAccumulator(currentInnings.getNonStriker()));
            }
        }
        for (Ball ball : balls) {
            BatterAccumulator acc = map.computeIfAbsent(ball.getBatter().getId(), id -> new BatterAccumulator(ball.getBatter()));
            acc.runs += ball.getBatterRuns();
            if (ball.getExtraType() != ExtraType.WIDE) {
                acc.ballsFaced++;
            }
            if (ball.getBatterRuns() == 4) {
                acc.fours++;
            } else if (ball.getBatterRuns() == 6) {
                acc.sixes++;
            }
            if (ball.isWicket() && ball.getDismissedPlayer() != null) {
                BatterAccumulator dismissed = map.computeIfAbsent(
                        ball.getDismissedPlayer().getId(),
                        id -> new BatterAccumulator(ball.getDismissedPlayer())
                );
                dismissed.out = true;
            }
        }

        UUID strikerId = currentInnings != null && currentInnings.getStriker() != null
                ? currentInnings.getStriker().getId()
                : null;
        return map.values().stream()
                .map(acc -> new BatterStatsResponse(
                        acc.player.getId(),
                        acc.player.getName(),
                        acc.runs,
                        acc.ballsFaced,
                        acc.fours,
                        acc.sixes,
                        acc.ballsFaced == 0 ? 0.0 : Math.round((acc.runs * 10000.0 / acc.ballsFaced)) / 100.0,
                        acc.out,
                        strikerId != null && strikerId.equals(acc.player.getId())
                ))
                .toList();
    }

    private List<BowlerStatsResponse> aggregateBowlingStats(Innings currentInnings, List<Ball> balls) {
        Map<UUID, BowlerAccumulator> map = new LinkedHashMap<>();
        if (currentInnings != null && currentInnings.getCurrentBowler() != null) {
            map.putIfAbsent(currentInnings.getCurrentBowler().getId(), new BowlerAccumulator(currentInnings.getCurrentBowler()));
        }
        for (Ball ball : balls) {
            BowlerAccumulator acc = map.computeIfAbsent(ball.getBowler().getId(), id -> new BowlerAccumulator(ball.getBowler()));
            if (ball.isLegal()) {
                acc.legalBalls++;
            }
            int conceded = ball.getBatterRuns();
            if (ball.getExtraType() == ExtraType.WIDE || ball.getExtraType() == ExtraType.NO_BALL) {
                conceded += ball.getExtraRuns();
            }
            acc.runsConceded += conceded;
            if (ball.isWicket()) {
                acc.wickets++;
            }
        }
        UUID currentBowlerId = currentInnings != null && currentInnings.getCurrentBowler() != null
                ? currentInnings.getCurrentBowler().getId()
                : null;
        return map.values().stream()
                .map(acc -> new BowlerStatsResponse(
                        acc.player.getId(),
                        acc.player.getName(),
                        CricketRulesEngine.formatOvers(acc.legalBalls),
                        acc.legalBalls,
                        acc.runsConceded,
                        acc.wickets,
                        acc.legalBalls == 0 ? 0.0 : Math.round((acc.runsConceded * 600.0 / acc.legalBalls)) / 100.0,
                        currentBowlerId != null && currentBowlerId.equals(acc.player.getId())
                ))
                .toList();
    }

    private static final class BatterAccumulator {
        final Player player;
        int runs;
        int ballsFaced;
        int fours;
        int sixes;
        boolean out;

        BatterAccumulator(Player player) {
            this.player = player;
        }
    }

    private static final class BowlerAccumulator {
        final Player player;
        int legalBalls;
        int runsConceded;
        int wickets;

        BowlerAccumulator(Player player) {
            this.player = player;
        }
    }

    public record InningsSnapshot(
            int inningsNumber,
            String battingTeamName,
            String battingTeamShort,
            String bowlingTeamName,
            String bowlingTeamShort,
            int totalRuns,
            int wickets,
            int legalBalls,
            String oversDisplay,
            double runRate,
            Integer targetRuns,
            InningsStatus status,
            String strikerName,
            String nonStrikerName,
            String bowlerName
    ) {
    }

    public record BallSummary(
            long seq,
            int inningsNumber,
            int overNumber,
            int deliveryNumber,
            String oversDisplay,
            String batter,
            String bowler,
            int batterRuns,
            int extraRuns,
            ExtraType extraType,
            int totalRuns,
            boolean wicket,
            String wicketType,
            int scoreAfter,
            int wicketsAfter
    ) {
    }

    public record MatchSnapshot(
            String matchId,
            String matchTitle,
            int oversPerInnings,
            int cycleNumber,
            long asOfSeq,
            String cycleResultSummary,
            InningsSnapshot currentInnings,
            List<InningsSnapshot> inningsList,
            List<BatterStatsResponse> battingStats,
            List<BowlerStatsResponse> bowlingStats,
            List<BallSummary> balls,
            String previousCycleResult
    ) {
    }
}
