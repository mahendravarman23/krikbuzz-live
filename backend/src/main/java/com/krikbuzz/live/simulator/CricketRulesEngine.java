package com.krikbuzz.live.simulator;

import com.krikbuzz.live.entity.ExtraType;
import com.krikbuzz.live.entity.Player;
import com.krikbuzz.live.entity.PlayingRole;
import com.krikbuzz.live.entity.Team;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

/**
 * Pure, stateless cricket scoring and state-transition rules engine.
 */
@Component
public class CricketRulesEngine {

    public record InningsDeliveryTransition(
            int overNumber,
            int deliveryNumber,
            int totalRuns,
            int scoreAfter,
            int wicketsAfter,
            int legalBallsAfter,
            Player batterAtCrease,
            Player nonStrikerAtCrease,
            Player bowlerUsed,
            Player dismissedPlayer,
            Player nextStriker,
            Player nextNonStriker,
            Player nextBowler,
            Player nextPreviousBowler,
            int nextBatterIndex,
            int nextOverDeliveries,
            boolean inningsCompleted
    ) {
    }

    public record MatchResult(
            Team winner,
            String summary
    ) {
    }

    public InningsDeliveryTransition applyDelivery(
            int previousRuns,
            int previousWickets,
            int previousLegalBalls,
            int previousOverDeliveries,
            int nextBatterIndex,
            Player striker,
            Player nonStriker,
            Player currentBowler,
            Player previousBowler,
            List<Player> battingLineup,
            List<Player> bowlingLineup,
            int oversPerInnings,
            Integer targetRuns,
            BallOutcome outcome
    ) {
        int overNumber = (previousLegalBalls / 6) + 1;
        int deliveryNumber = previousOverDeliveries + 1;
        int totalRuns = outcome.totalRuns();
        int scoreAfter = previousRuns + totalRuns;
        int wicketsAfter = previousWickets + (outcome.wicket() ? 1 : 0);
        int legalBallsAfter = previousLegalBalls + (outcome.legal() ? 1 : 0);

        Player dismissedPlayer = outcome.wicket() ? striker : null;
        Player nextStriker = striker;
        Player nextNonStriker = nonStriker;
        int updatedNextBatterIndex = nextBatterIndex;

        if (outcome.wicket()) {
            if (wicketsAfter < 10 && updatedNextBatterIndex < battingLineup.size()) {
                nextStriker = battingLineup.get(updatedNextBatterIndex);
                updatedNextBatterIndex++;
            } else {
                nextStriker = null;
            }
        } else if (shouldRotateStrikeForRuns(outcome)) {
            Player temp = nextStriker;
            nextStriker = nextNonStriker;
            nextNonStriker = temp;
        }

        int maxLegalBalls = oversPerInnings * 6;
        boolean targetReached = targetRuns != null && scoreAfter >= targetRuns;
        boolean inningsCompleted = targetReached || legalBallsAfter >= maxLegalBalls || wicketsAfter >= 10;

        boolean overCompleted = outcome.legal() && (legalBallsAfter % 6 == 0);
        int nextOverDeliveries = overCompleted ? 0 : deliveryNumber;
        Player nextBowler = currentBowler;
        Player nextPreviousBowler = previousBowler;

        if (overCompleted && !inningsCompleted) {
            Player temp = nextStriker;
            nextStriker = nextNonStriker;
            nextNonStriker = temp;

            nextPreviousBowler = currentBowler;
            nextBowler = selectNextBowler(bowlingLineup, currentBowler.getId());
        }

        return new InningsDeliveryTransition(
                overNumber,
                deliveryNumber,
                totalRuns,
                scoreAfter,
                wicketsAfter,
                legalBallsAfter,
                striker,
                nonStriker,
                currentBowler,
                dismissedPlayer,
                nextStriker,
                nextNonStriker,
                nextBowler,
                nextPreviousBowler,
                updatedNextBatterIndex,
                nextOverDeliveries,
                inningsCompleted
        );
    }

    public static String formatOvers(int legalBalls) {
        return (legalBalls / 6) + "." + (legalBalls % 6);
    }

    public static double calculateRunRate(int totalRuns, int legalBalls) {
        if (legalBalls <= 0) {
            return 0.0;
        }
        return Math.round(((totalRuns * 6.0) / legalBalls) * 100.0) / 100.0;
    }

    public MatchResult determineMatchResult(
            Team firstBattingTeam,
            Team secondBattingTeam,
            int firstInningsRuns,
            int secondInningsRuns,
            int secondInningsWickets
    ) {
        if (secondInningsRuns > firstInningsRuns) {
            int wicketsRemaining = 10 - secondInningsWickets;
            return new MatchResult(
                    secondBattingTeam,
                    secondBattingTeam.getName() + " won by " + wicketsRemaining
                            + (wicketsRemaining == 1 ? " wicket" : " wickets")
            );
        }
        if (firstInningsRuns > secondInningsRuns) {
            int runMargin = firstInningsRuns - secondInningsRuns;
            return new MatchResult(
                    firstBattingTeam,
                    firstBattingTeam.getName() + " won by " + runMargin
                            + (runMargin == 1 ? " run" : " runs")
            );
        }
        return new MatchResult(null, "Match Tied");
    }

    public Player selectOpeningBowler(List<Player> bowlingLineup) {
        return bowlingLineup.stream()
                .filter(p -> p.getPlayingRole() == PlayingRole.BOWLER || p.getPlayingRole() == PlayingRole.ALL_ROUNDER)
                .findFirst()
                .orElse(bowlingLineup.get(bowlingLineup.size() - 1));
    }

    public Player selectNextBowler(List<Player> bowlingLineup, UUID previousBowlerId) {
        List<Player> eligibleBowlers = bowlingLineup.stream()
                .filter(p -> p.getPlayingRole() == PlayingRole.BOWLER || p.getPlayingRole() == PlayingRole.ALL_ROUNDER)
                .filter(p -> !p.getId().equals(previousBowlerId))
                .toList();
        if (eligibleBowlers.isEmpty()) {
            return bowlingLineup.stream()
                    .filter(p -> !p.getId().equals(previousBowlerId))
                    .findFirst()
                    .orElse(bowlingLineup.get(0));
        }
        int currentIndex = -1;
        List<Player> allBowlers = bowlingLineup.stream()
                .filter(p -> p.getPlayingRole() == PlayingRole.BOWLER || p.getPlayingRole() == PlayingRole.ALL_ROUNDER)
                .toList();
        for (int i = 0; i < allBowlers.size(); i++) {
            if (allBowlers.get(i).getId().equals(previousBowlerId)) {
                currentIndex = i;
                break;
            }
        }
        if (currentIndex >= 0 && allBowlers.size() > 1) {
            return allBowlers.get((currentIndex + 1) % allBowlers.size());
        }
        return eligibleBowlers.get(0);
    }

    private static boolean shouldRotateStrikeForRuns(BallOutcome outcome) {
        if (outcome.extraType() == ExtraType.WIDE) {
            return false;
        }
        if (outcome.extraType() == ExtraType.BYE || outcome.extraType() == ExtraType.LEG_BYE) {
            return outcome.extraRuns() % 2 == 1;
        }
        return outcome.batterRuns() % 2 == 1;
    }
}
