package com.krikbuzz.live.simulator;

import com.krikbuzz.live.entity.ExtraType;
import com.krikbuzz.live.entity.Player;
import com.krikbuzz.live.entity.PlayingRole;
import com.krikbuzz.live.entity.Team;
import com.krikbuzz.live.entity.WicketType;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class CricketRulesEngineTest {

    private CricketRulesEngine engine;
    private Team teamA;
    private Team teamB;
    private List<Player> battingLineup;
    private List<Player> bowlingLineup;

    @BeforeEach
    void setUp() {
        engine = new CricketRulesEngine();
        teamA = new Team(UUID.randomUUID(), "Mumbai Mavericks", "MUM");
        teamB = new Team(UUID.randomUUID(), "Bengaluru Strikers", "BLR");

        battingLineup = new ArrayList<>();
        bowlingLineup = new ArrayList<>();
        for (int i = 1; i <= 11; i++) {
            PlayingRole role = i <= 5 ? PlayingRole.BATTER : (i <= 7 ? PlayingRole.ALL_ROUNDER : PlayingRole.BOWLER);
            battingLineup.add(new Player(UUID.randomUUID(), teamA, "Batter " + i, role));
            bowlingLineup.add(new Player(UUID.randomUUID(), teamB, "Bowler " + i, role));
        }
    }

    @Test
    void legalDotBallAdvancesLegalBallsWithoutChangingScoreOrStrike() {
        Player s = battingLineup.get(0);
        Player ns = battingLineup.get(1);
        Player b = bowlingLineup.get(7);

        var t = engine.applyDelivery(0, 0, 0, 0, 2, s, ns, b, null, battingLineup, bowlingLineup, 10, null, BallOutcome.dot());

        assertThat(t.scoreAfter()).isZero();
        assertThat(t.legalBallsAfter()).isEqualTo(1);
        assertThat(t.nextStriker()).isEqualTo(s);
        assertThat(t.nextNonStriker()).isEqualTo(ns);
        assertThat(CricketRulesEngine.formatOvers(t.legalBallsAfter())).isEqualTo("0.1");
    }

    @Test
    void singleRotatesStrikeWhileFourAndSixDoNot() {
        Player s = battingLineup.get(0);
        Player ns = battingLineup.get(1);
        Player b = bowlingLineup.get(7);

        var single = engine.applyDelivery(0, 0, 0, 0, 2, s, ns, b, null, battingLineup, bowlingLineup, 10, null, BallOutcome.runs(1));
        assertThat(single.scoreAfter()).isEqualTo(1);
        assertThat(single.nextStriker()).isEqualTo(ns);
        assertThat(single.nextNonStriker()).isEqualTo(s);

        var four = engine.applyDelivery(1, 0, 1, 1, 2, ns, s, b, null, battingLineup, bowlingLineup, 10, null, BallOutcome.runs(4));
        assertThat(four.scoreAfter()).isEqualTo(5);
        assertThat(four.nextStriker()).isEqualTo(ns);

        var six = engine.applyDelivery(5, 0, 2, 2, 2, ns, s, b, null, battingLineup, bowlingLineup, 10, null, BallOutcome.runs(6));
        assertThat(six.scoreAfter()).isEqualTo(11);
        assertThat(six.nextStriker()).isEqualTo(ns);
    }

    @Test
    void wideAndNoBallDoNotIncrementLegalBallsAndHandleExtrasSeparately() {
        Player s = battingLineup.get(0);
        Player ns = battingLineup.get(1);
        Player b = bowlingLineup.get(7);

        var wide = engine.applyDelivery(0, 0, 0, 0, 2, s, ns, b, null, battingLineup, bowlingLineup, 10, null, BallOutcome.wide());
        assertThat(wide.scoreAfter()).isEqualTo(1);
        assertThat(wide.legalBallsAfter()).isZero();
        assertThat(wide.overNumber()).isEqualTo(1);
        assertThat(wide.deliveryNumber()).isEqualTo(1);
        assertThat(wide.nextStriker()).isEqualTo(s);

        var noBallWithSingle = engine.applyDelivery(1, 0, 0, 1, 2, s, ns, b, null, battingLineup, bowlingLineup, 10, null, BallOutcome.noBall(1));
        assertThat(noBallWithSingle.scoreAfter()).isEqualTo(3);
        assertThat(noBallWithSingle.legalBallsAfter()).isZero();
        assertThat(noBallWithSingle.deliveryNumber()).isEqualTo(2);
        assertThat(noBallWithSingle.nextStriker()).isEqualTo(ns);
    }

    @Test
    void byesAndLegByesAreLegalAndRotateStrikeOnOddRuns() {
        Player s = battingLineup.get(0);
        Player ns = battingLineup.get(1);
        Player b = bowlingLineup.get(7);

        var bye = engine.applyDelivery(0, 0, 0, 0, 2, s, ns, b, null, battingLineup, bowlingLineup, 10, null, BallOutcome.bye(1));
        assertThat(bye.scoreAfter()).isEqualTo(1);
        assertThat(bye.legalBallsAfter()).isEqualTo(1);
        assertThat(bye.nextStriker()).isEqualTo(ns);

        var legBye = engine.applyDelivery(1, 0, 1, 1, 2, ns, s, b, null, battingLineup, bowlingLineup, 10, null, BallOutcome.legBye(1));
        assertThat(legBye.scoreAfter()).isEqualTo(2);
        assertThat(legBye.legalBallsAfter()).isEqualTo(2);
        assertThat(legBye.nextStriker()).isEqualTo(s);
    }

    @Test
    void rejectsInvalidIllegalDeliveryCombinations() {
        assertThatThrownBy(() -> new BallOutcome(1, 1, ExtraType.WIDE, false, false, null))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new BallOutcome(0, 1, ExtraType.NO_BALL, false, true, WicketType.BOWLED))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void wicketReplacesStrikerAndAllOutEndsInnings() {
        Player s = battingLineup.get(0);
        Player ns = battingLineup.get(1);
        Player b = bowlingLineup.get(7);

        var wicket1 = engine.applyDelivery(10, 0, 3, 3, 2, s, ns, b, null, battingLineup, bowlingLineup, 10, null, BallOutcome.wicket(WicketType.BOWLED));
        assertThat(wicket1.wicketsAfter()).isEqualTo(1);
        assertThat(wicket1.dismissedPlayer()).isEqualTo(s);
        assertThat(wicket1.nextStriker()).isEqualTo(battingLineup.get(2));
        assertThat(wicket1.nextBatterIndex()).isEqualTo(3);
        assertThat(wicket1.inningsCompleted()).isFalse();

        var tenthWicket = engine.applyDelivery(80, 9, 40, 4, 11, battingLineup.get(10), ns, b, null, battingLineup, bowlingLineup, 10, null, BallOutcome.wicket(WicketType.CAUGHT));
        assertThat(tenthWicket.wicketsAfter()).isEqualTo(10);
        assertThat(tenthWicket.inningsCompleted()).isTrue();
    }

    @Test
    void overBoundaryFormatsOversRotatesStrikeAndChangesBowler() {
        Player s = battingLineup.get(0);
        Player ns = battingLineup.get(1);
        Player b = bowlingLineup.get(7);

        var sixthBall = engine.applyDelivery(12, 0, 5, 5, 2, s, ns, b, null, battingLineup, bowlingLineup, 10, null, BallOutcome.dot());
        assertThat(sixthBall.legalBallsAfter()).isEqualTo(6);
        assertThat(CricketRulesEngine.formatOvers(sixthBall.legalBallsAfter())).isEqualTo("1.0");
        assertThat(sixthBall.nextOverDeliveries()).isZero();
        assertThat(sixthBall.nextStriker()).isEqualTo(ns);
        assertThat(sixthBall.nextNonStriker()).isEqualTo(s);
        assertThat(sixthBall.nextBowler()).isNotEqualTo(b);
        assertThat(sixthBall.nextPreviousBowler()).isEqualTo(b);
    }

    @Test
    void runRateAndMatchResultsAreAccurate() {
        assertThat(CricketRulesEngine.calculateRunRate(10, 0)).isZero();
        assertThat(CricketRulesEngine.formatOvers(5)).isEqualTo("0.5");
        assertThat(CricketRulesEngine.formatOvers(6)).isEqualTo("1.0");
        assertThat(CricketRulesEngine.formatOvers(10)).isEqualTo("1.4");
        assertThat(CricketRulesEngine.formatOvers(35)).isEqualTo("5.5");
        assertThat(CricketRulesEngine.calculateRunRate(35, 35)).isEqualTo(6.0);

        var winByRuns = engine.determineMatchResult(teamA, teamB, 100, 85, 6);
        assertThat(winByRuns.winner()).isEqualTo(teamA);
        assertThat(winByRuns.summary()).contains("15 runs");

        var winByWickets = engine.determineMatchResult(teamA, teamB, 100, 101, 4);
        assertThat(winByWickets.winner()).isEqualTo(teamB);
        assertThat(winByWickets.summary()).contains("6 wickets");

        var tie = engine.determineMatchResult(teamA, teamB, 100, 100, 8);
        assertThat(tie.winner()).isNull();
        assertThat(tie.summary()).isEqualTo("Match Tied");
    }

    @Test
    void chaseTargetReachedEndsSecondInningsImmediately() {
        Player s = bowlingLineup.get(0);
        Player ns = bowlingLineup.get(1);
        Player b = battingLineup.get(7);

        var chaseWin = engine.applyDelivery(99, 2, 30, 0, 4, s, ns, b, null, bowlingLineup, battingLineup, 10, 101, BallOutcome.runs(4));
        assertThat(chaseWin.scoreAfter()).isEqualTo(103);
        assertThat(chaseWin.inningsCompleted()).isTrue();
    }
}
