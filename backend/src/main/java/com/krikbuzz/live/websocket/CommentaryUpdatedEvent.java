package com.krikbuzz.live.websocket;

import com.krikbuzz.live.entity.CommentaryStatus;

/**
 * Domain event published after commentary persistence commits to PostgreSQL.
 */
public record CommentaryUpdatedEvent(
        String matchId,
        long ballSeq,
        String commentary,
        CommentaryStatus status
) {
    public CommentaryWsMessage toWsMessage() {
        return new CommentaryWsMessage("commentary", matchId, ballSeq, commentary, status);
    }

    public record CommentaryWsMessage(
            String type,
            String matchId,
            long ballSeq,
            String commentary,
            CommentaryStatus status
    ) {
    }
}
