package com.krikbuzz.live.websocket;

import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

/**
 * Native WebSocket handler for /ws?matchId=<id>&since=<seq>.
 */
@Component
public class MatchWebSocketHandler extends TextWebSocketHandler {

    private final MatchWebSocketHub hub;

    public MatchWebSocketHandler(MatchWebSocketHub hub) {
        this.hub = hub;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) {
        String matchId = (String) session.getAttributes().get(MatchHandshakeInterceptor.ATTR_MATCH_ID);
        Long since = (Long) session.getAttributes().get(MatchHandshakeInterceptor.ATTR_SINCE);
        if (matchId == null || since == null) {
            try {
                session.close(CloseStatus.BAD_DATA);
            } catch (Exception ignored) {
            }
            return;
        }
        hub.registerAndReplay(matchId, since, session);
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        String matchId = (String) session.getAttributes().get(MatchHandshakeInterceptor.ATTR_MATCH_ID);
        if (matchId != null) {
            hub.unregister(matchId, session);
        }
    }

    @Override
    public void handleTransportError(WebSocketSession session, Throwable exception) {
        String matchId = (String) session.getAttributes().get(MatchHandshakeInterceptor.ATTR_MATCH_ID);
        if (matchId != null) {
            hub.unregister(matchId, session);
        }
        try {
            if (session.isOpen()) {
                session.close(CloseStatus.SERVER_ERROR);
            }
        } catch (Exception ignored) {
        }
    }
}
