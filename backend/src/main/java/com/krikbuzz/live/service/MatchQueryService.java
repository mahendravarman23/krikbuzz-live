package com.krikbuzz.live.service;

import com.krikbuzz.live.dto.BallReplayResponse;
import com.krikbuzz.live.dto.BallResponse;
import com.krikbuzz.live.dto.BatterStatsResponse;
import com.krikbuzz.live.dto.BowlerStatsResponse;
import com.krikbuzz.live.dto.InningsSummaryResponse;
import com.krikbuzz.live.dto.MatchDetailResponse;
import com.krikbuzz.live.dto.MatchSummaryResponse;
import com.krikbuzz.live.dto.TeamSummaryResponse;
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
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Read-only match query service providing consistent scoreboard snapshots,
 * derived player statistics, and ordered ball replay.
 */
@Service
public class MatchQueryService {

    private final MatchRepository matchRepository;
    private final MatchCycleRepository matchCycleRepository;
    private final InningsRepository inningsRepository;
    private final BallRepository ballRepository;

    public MatchQueryService(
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
    public List<MatchSummaryResponse> listMatches() {
        List<Match> matches = matchRepository.findAllWithTeams(PageRequest.of(0, 50));
        return matches.stream().map(this::toSummary).toList();
    }

    @Transactional(readOnly = true)
    public MatchDetailResponse getMatchDetail(String matchId) {
        Match match = matchRepository.findByIdWithTeams(matchId)
                .orElseThrow(() -> new ResourceNotFoundException("Match not found: " + matchId));

        MatchCycle activeCycle = matchCycleRepository
                .findFirstByMatchIdAndStatusOrderByCycleNumberDesc(match.getId(), MatchCycleStatus.LIVE)
                .orElse(null);

        List<Innings> cycleInnings = activeCycle != null
                ? inningsRepository.findByMatchCycleIdWithDetailsOrderByInningsNumberAsc(activeCycle.getId())
                : List.of();

        Innings currentInnings = cycleInnings.stream()
                .filter(i -> i.getStatus() == InningsStatus.IN_PROGRESS)
                .findFirst()
                .orElse(cycleInnings.isEmpty() ? null : cycleInnings.get(cycleInnings.size() - 1));

        List<Ball> inningsBalls = currentInnings != null
                ? ballRepository.findByInningsIdWithPlayersOrderBySeqAsc(currentInnings.getId())
                : List.of();

        String lastCycleResult = null;
        if (match.getCurrentCycle() > 1) {
            lastCycleResult = matchCycleRepository
                    .findByMatchIdAndCycleNumber(match.getId(), match.getCurrentCycle() - 1)
                    .map(MatchCycle::getResultSummary)
                    .orElse(null);
        }

        return new MatchDetailResponse(
                match.getId(),
                match.getTitle(),
                match.getStatus().name(),
                match.getCurrentCycle(),
                match.getLastSeq(),
                match.getOversPerInnings(),
                TeamSummaryResponse.from(match.getTeamA()),
                TeamSummaryResponse.from(match.getTeamB()),
                currentInnings != null ? InningsSummaryResponse.from(currentInnings) : null,
                cycleInnings.stream().map(InningsSummaryResponse::from).toList(),
                deriveBattingStats(currentInnings, inningsBalls),
                deriveBowlingStats(currentInnings, inningsBalls),
                lastCycleResult
        );
    }

    @Transactional(readOnly = true)
    public BallReplayResponse getBallsSince(String matchId, long sinceSeq) {
        if (sinceSeq < 0) {
            throw new IllegalArgumentException("since must be greater than or equal to 0");
        }
        if (!matchRepository.existsById(matchId)) {
            throw new ResourceNotFoundException("Match not found: " + matchId);
        }
        List<BallResponse> balls = ballRepository.findReplayBalls(matchId, sinceSeq)
                .stream()
                .map(BallResponse::from)
                .toList();
        return new BallReplayResponse(balls);
    }

    private MatchSummaryResponse toSummary(Match match) {
        MatchCycle activeCycle = matchCycleRepository
                .findFirstByMatchIdAndStatusOrderByCycleNumberDesc(match.getId(), MatchCycleStatus.LIVE)
                .orElse(null);

        InningsSummaryResponse currentInnings = null;
        if (activeCycle != null) {
            List<Innings> inningsList = inningsRepository.findByMatchCycleIdWithDetailsOrderByInningsNumberAsc(activeCycle.getId());
            currentInnings = inningsList.stream()
                    .filter(i -> i.getStatus() == InningsStatus.IN_PROGRESS)
                    .findFirst()
                    .or(() -> inningsList.stream().reduce((first, second) -> second))
                    .map(InningsSummaryResponse::from)
                    .orElse(null);
        }

        return new MatchSummaryResponse(
                match.getId(),
                match.getTitle(),
                match.getStatus().name(),
                match.getCurrentCycle(),
                match.getLastSeq(),
                match.getOversPerInnings(),
                TeamSummaryResponse.from(match.getTeamA()),
                TeamSummaryResponse.from(match.getTeamB()),
                currentInnings
        );
    }

    private List<BatterStatsResponse> deriveBattingStats(Innings innings, List<Ball> balls) {
        if (innings == null) {
            return List.of();
        }
        Map<UUID, BatterAccumulator> map = new LinkedHashMap<>();
        if (innings.getStriker() != null) {
            map.putIfAbsent(innings.getStriker().getId(), new BatterAccumulator(innings.getStriker()));
        }
        if (innings.getNonStriker() != null) {
            map.putIfAbsent(innings.getNonStriker().getId(), new BatterAccumulator(innings.getNonStriker()));
        }

        for (Ball ball : balls) {
            Player batter = ball.getBatter();
            BatterAccumulator acc = map.computeIfAbsent(batter.getId(), id -> new BatterAccumulator(batter));
            acc.runs += ball.getBatterRuns();
            if (ball.getExtraType() != ExtraType.WIDE) {
                acc.ballsFaced += 1;
            }
            if (ball.getBatterRuns() == 4) {
                acc.fours += 1;
            } else if (ball.getBatterRuns() == 6) {
                acc.sixes += 1;
            }
            if (ball.isWicket() && ball.getDismissedPlayer() != null) {
                Player dismissed = ball.getDismissedPlayer();
                map.computeIfAbsent(dismissed.getId(), id -> new BatterAccumulator(dismissed)).dismissed = true;
            }
        }

        UUID strikerId = innings.getStriker() != null ? innings.getStriker().getId() : null;
        List<BatterStatsResponse> result = new ArrayList<>(map.size());
        for (BatterAccumulator acc : map.values()) {
            double sr = acc.ballsFaced == 0
                    ? 0.0
                    : Math.round(((acc.runs * 100.0) / acc.ballsFaced) * 100.0) / 100.0;
            result.add(new BatterStatsResponse(
                    acc.player.getId(),
                    acc.player.getName(),
                    acc.runs,
                    acc.ballsFaced,
                    acc.fours,
                    acc.sixes,
                    sr,
                    acc.dismissed,
                    acc.player.getId().equals(strikerId)
            ));
        }
        return result;
    }

    private List<BowlerStatsResponse> deriveBowlingStats(Innings innings, List<Ball> balls) {
        if (innings == null) {
            return List.of();
        }
        Map<UUID, BowlerAccumulator> map = new LinkedHashMap<>();
        if (innings.getCurrentBowler() != null) {
            map.putIfAbsent(innings.getCurrentBowler().getId(), new BowlerAccumulator(innings.getCurrentBowler()));
        }

        for (Ball ball : balls) {
            Player bowler = ball.getBowler();
            BowlerAccumulator acc = map.computeIfAbsent(bowler.getId(), id -> new BowlerAccumulator(bowler));
            if (ball.isLegal()) {
                acc.legalBalls += 1;
            }
            int bowlerExtras = (ball.getExtraType() == ExtraType.WIDE || ball.getExtraType() == ExtraType.NO_BALL)
                    ? ball.getExtraRuns()
                    : 0;
            acc.runsConceded += ball.getBatterRuns() + bowlerExtras;
            if (ball.isWicket()) {
                acc.wickets += 1;
            }
        }

        UUID currentBowlerId = innings.getCurrentBowler() != null ? innings.getCurrentBowler().getId() : null;
        List<BowlerStatsResponse> result = new ArrayList<>(map.size());
        for (BowlerAccumulator acc : map.values()) {
            double econ = CricketRulesEngine.calculateRunRate(acc.runsConceded, acc.legalBalls);
            result.add(new BowlerStatsResponse(
                    acc.player.getId(),
                    acc.player.getName(),
                    CricketRulesEngine.formatOvers(acc.legalBalls),
                    acc.legalBalls,
                    acc.runsConceded,
                    acc.wickets,
                    econ,
                    acc.player.getId().equals(currentBowlerId)
            ));
        }
        return result;
    }

    private static final class BatterAccumulator {
        final Player player;
        int runs;
        int ballsFaced;
        int fours;
        int sixes;
        boolean dismissed;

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
}
