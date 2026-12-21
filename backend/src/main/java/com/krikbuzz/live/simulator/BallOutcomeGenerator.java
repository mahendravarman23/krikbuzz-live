package com.krikbuzz.live.simulator;

import com.krikbuzz.live.entity.WicketType;
import org.springframework.stereotype.Component;

import java.util.random.RandomGenerator;

/**
 * Weighted random generator for realistic T10/limited-overs cricket delivery outcomes.
 */
@Component
public class BallOutcomeGenerator {

    private final RandomGenerator random;

    public BallOutcomeGenerator() {
        this(new java.util.Random());
    }

    public BallOutcomeGenerator(RandomGenerator random) {
        this.random = random;
    }

    public BallOutcome nextOutcome() {
        int roll = random.nextInt(100);
        if (roll < 30) {
            return BallOutcome.dot();
        }
        if (roll < 58) {
            return BallOutcome.runs(1);
        }
        if (roll < 68) {
            return BallOutcome.runs(2);
        }
        if (roll < 70) {
            return BallOutcome.runs(3);
        }
        if (roll < 82) {
            return BallOutcome.runs(4);
        }
        if (roll < 87) {
            return BallOutcome.runs(6);
        }
        if (roll < 91) {
            return BallOutcome.wide();
        }
        if (roll < 93) {
            int nbRoll = random.nextInt(10);
            int batterRuns = nbRoll < 6 ? 0 : (nbRoll < 9 ? 1 : 4);
            return BallOutcome.noBall(batterRuns);
        }
        if (roll < 94) {
            return BallOutcome.bye(1);
        }
        if (roll < 96) {
            return BallOutcome.legBye(1);
        }
        WicketType type = random.nextBoolean() ? WicketType.BOWLED : WicketType.CAUGHT;
        return BallOutcome.wicket(type);
    }
}
