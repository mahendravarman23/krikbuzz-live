package com.krikbuzz.live.simulator;

import java.util.UUID;

/**
 * Domain event published inside the simulation transaction when an innings completes.
 */
public record InningsCompletedEvent(
        String matchId,
        UUID matchCycleId,
        UUID inningsId,
        int cycleNumber,
        int inningsNumber
) {
}
