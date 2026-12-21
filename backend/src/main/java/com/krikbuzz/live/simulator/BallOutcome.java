package com.krikbuzz.live.simulator;

import com.krikbuzz.live.entity.ExtraType;
import com.krikbuzz.live.entity.WicketType;

/**
 * Immutable representation of a single cricket delivery outcome before state application.
 */
public record BallOutcome(
        int batterRuns,
        int extraRuns,
        ExtraType extraType,
        boolean legal,
        boolean wicket,
        WicketType wicketType
) {
    public BallOutcome {
        if (batterRuns < 0 || extraRuns < 0) {
            throw new IllegalArgumentException("Runs cannot be negative");
        }
        if (extraType == null) {
            throw new IllegalArgumentException("ExtraType is required");
        }
        if (extraType == ExtraType.WIDE) {
            if (legal || batterRuns != 0 || extraRuns < 1 || wicket) {
                throw new IllegalArgumentException("Invalid WIDE delivery combination");
            }
        }
        if (extraType == ExtraType.NO_BALL) {
            if (legal || extraRuns < 1 || wicketType == WicketType.BOWLED) {
                throw new IllegalArgumentException("Invalid NO_BALL delivery combination");
            }
        }
        if (extraType == ExtraType.BYE || extraType == ExtraType.LEG_BYE) {
            if (!legal || batterRuns != 0 || extraRuns < 1 || wicket) {
                throw new IllegalArgumentException("Invalid BYE/LEG_BYE delivery combination");
            }
        }
        if (wicket && wicketType == null) {
            throw new IllegalArgumentException("WicketType is required when wicket is true");
        }
        if (!wicket && wicketType != null) {
            throw new IllegalArgumentException("WicketType must be null when wicket is false");
        }
    }

    public int totalRuns() {
        return batterRuns + extraRuns;
    }

    public static BallOutcome dot() {
        return new BallOutcome(0, 0, ExtraType.NONE, true, false, null);
    }

    public static BallOutcome runs(int runs) {
        return new BallOutcome(runs, 0, ExtraType.NONE, true, false, null);
    }

    public static BallOutcome wide() {
        return new BallOutcome(0, 1, ExtraType.WIDE, false, false, null);
    }

    public static BallOutcome noBall(int batterRuns) {
        return new BallOutcome(batterRuns, 1, ExtraType.NO_BALL, false, false, null);
    }

    public static BallOutcome bye(int runs) {
        return new BallOutcome(0, runs, ExtraType.BYE, true, false, null);
    }

    public static BallOutcome legBye(int runs) {
        return new BallOutcome(0, runs, ExtraType.LEG_BYE, true, false, null);
    }

    public static BallOutcome wicket(WicketType type) {
        return new BallOutcome(0, 0, ExtraType.NONE, true, true, type);
    }
}
