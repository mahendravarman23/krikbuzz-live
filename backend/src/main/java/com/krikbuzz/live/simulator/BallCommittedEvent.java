package com.krikbuzz.live.simulator;

import com.krikbuzz.live.dto.BallResponse;

/**
 * Domain event published inside the simulation transaction and consumed
 * via @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT).
 */
public record BallCommittedEvent(
        String matchId,
        long seq,
        BallResponse ball
) {
}
