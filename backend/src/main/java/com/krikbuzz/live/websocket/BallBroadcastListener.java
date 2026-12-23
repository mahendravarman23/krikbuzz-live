package com.krikbuzz.live.websocket;

import com.krikbuzz.live.simulator.BallCommittedEvent;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

/**
 * Listens for committed ball events strictly after PostgreSQL transaction commit.
 * Never broadcasts rolled-back deliveries or blocks the simulation transaction.
 */
@Component
public class BallBroadcastListener {

    private final MatchWebSocketHub hub;

    public BallBroadcastListener(MatchWebSocketHub hub) {
        this.hub = hub;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onBallCommitted(BallCommittedEvent event) {
        hub.notifyBallCommittedAsync(event.matchId(), event.seq(), event.ball());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onChatCommitted(ChatCommittedEvent event) {
        hub.notifyChatCommittedAsync(event.matchId(), event.message());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onCommentaryUpdated(CommentaryUpdatedEvent event) {
        hub.notifyCommentaryUpdatedAsync(event.matchId(), event);
    }
}
