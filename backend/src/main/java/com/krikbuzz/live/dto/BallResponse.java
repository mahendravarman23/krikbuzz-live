package com.krikbuzz.live.dto;

import com.krikbuzz.live.entity.Ball;
import com.krikbuzz.live.entity.CommentaryStatus;
import com.krikbuzz.live.entity.ExtraType;
import com.krikbuzz.live.entity.WicketType;
import com.krikbuzz.live.simulator.CricketRulesEngine;

import java.time.Instant;

/**
 * Stable delivery DTO for REST replay and future WebSocket broadcast.
 */
public record BallResponse(
        String type,
        String matchId,
        long seq,
        int cycle,
        int innings,
        int over,
        int deliveryNumber,
        String batter,
        String bowler,
        int batterRuns,
        int extraRuns,
        ExtraType extraType,
        int totalRuns,
        boolean isLegal,
        boolean isWicket,
        WicketType wicketType,
        int scoreAfter,
        int wicketsAfter,
        int legalBallsAfter,
        String overs,
        double runRate,
        String commentary,
        CommentaryStatus commentaryStatus,
        Instant createdAt,
        boolean leaderboardChanged
) {
    public static BallResponse from(Ball ball) {
        return from(ball, false);
    }

    public static BallResponse from(Ball ball, boolean leaderboardChanged) {
        return new BallResponse(
                "ball",
                ball.getMatch().getId(),
                ball.getSeq(),
                ball.getMatchCycle().getCycleNumber(),
                ball.getInnings().getInningsNumber(),
                ball.getOverNumber(),
                ball.getDeliveryNumber(),
                ball.getBatter().getName(),
                ball.getBowler().getName(),
                ball.getBatterRuns(),
                ball.getExtraRuns(),
                ball.getExtraType(),
                ball.getTotalRuns(),
                ball.isLegal(),
                ball.isWicket(),
                ball.getWicketType(),
                ball.getScoreAfter(),
                ball.getWicketsAfter(),
                ball.getLegalBallsAfter(),
                CricketRulesEngine.formatOvers(ball.getLegalBallsAfter()),
                CricketRulesEngine.calculateRunRate(ball.getScoreAfter(), ball.getLegalBallsAfter()),
                ball.getCommentary(),
                ball.getCommentaryStatus(),
                ball.getCreatedAt(),
                leaderboardChanged
        );
    }
}
