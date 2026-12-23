package com.krikbuzz.live.ai;

import com.krikbuzz.live.entity.Ball;
import com.krikbuzz.live.entity.ExtraType;
import com.krikbuzz.live.entity.WicketType;
import com.krikbuzz.live.simulator.CricketRulesEngine;

import java.util.UUID;

/**
 * Immutable grounded facts DTO for a single committed delivery.
 * Contains only authoritative data persisted for this ball.
 */
public record CommentaryInput(
        UUID ballId,
        String matchId,
        int cycle,
        int innings,
        long seq,
        int overNumber,
        int deliveryNumber,
        String oversDisplay,
        String batter,
        String bowler,
        int batterRuns,
        int extraRuns,
        ExtraType extraType,
        int totalRuns,
        boolean legal,
        boolean wicket,
        WicketType wicketType,
        String dismissedPlayer,
        int scoreAfter,
        int wicketsAfter,
        int legalBallsAfter
) {
    public static CommentaryInput from(Ball ball) {
        return new CommentaryInput(
                ball.getId(),
                ball.getMatch().getId(),
                ball.getMatchCycle().getCycleNumber(),
                ball.getInnings().getInningsNumber(),
                ball.getSeq(),
                ball.getOverNumber(),
                ball.getDeliveryNumber(),
                CricketRulesEngine.formatOvers(ball.getLegalBallsAfter()),
                ball.getBatter().getName(),
                ball.getBowler().getName(),
                ball.getBatterRuns(),
                ball.getExtraRuns(),
                ball.getExtraType(),
                ball.getTotalRuns(),
                ball.isLegal(),
                ball.isWicket(),
                ball.getWicketType(),
                ball.getDismissedPlayer() != null ? ball.getDismissedPlayer().getName() : null,
                ball.getScoreAfter(),
                ball.getWicketsAfter(),
                ball.getLegalBallsAfter()
        );
    }
}
