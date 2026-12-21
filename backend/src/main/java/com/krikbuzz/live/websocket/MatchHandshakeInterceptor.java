package com.krikbuzz.live.websocket;

import com.krikbuzz.live.entity.Match;
import com.krikbuzz.live.repository.MatchRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.util.MultiValueMap;
import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;
import org.springframework.web.util.UriComponentsBuilder;

import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Validates matchId and since query parameters during the WebSocket HTTP upgrade handshake.
 */
@Component
public class MatchHandshakeInterceptor implements HandshakeInterceptor {

    public static final String ATTR_MATCH_ID = "krikbuzz.matchId";
    public static final String ATTR_SINCE = "krikbuzz.since";

    private static final Set<String> ALLOWED_PARAMS = Set.of("matchId", "since");

    private final MatchRepository matchRepository;

    public MatchHandshakeInterceptor(MatchRepository matchRepository) {
        this.matchRepository = matchRepository;
    }

    @Override
    public boolean beforeHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler wsHandler,
            Map<String, Object> attributes
    ) {
        MultiValueMap<String, String> params = UriComponentsBuilder
                .fromUri(request.getURI())
                .build()
                .getQueryParams();

        for (String key : params.keySet()) {
            if (!ALLOWED_PARAMS.contains(key)) {
                response.setStatusCode(HttpStatus.BAD_REQUEST);
                return false;
            }
        }

        String matchId = params.getFirst("matchId");
        if (matchId == null || matchId.isBlank() || params.get("matchId").size() > 1) {
            response.setStatusCode(HttpStatus.BAD_REQUEST);
            return false;
        }
        String trimmedMatchId = matchId.trim();

        long since = 0L;
        if (params.containsKey("since")) {
            if (params.get("since").size() > 1) {
                response.setStatusCode(HttpStatus.BAD_REQUEST);
                return false;
            }
            String rawSince = params.getFirst("since");
            if (rawSince == null || rawSince.isBlank()) {
                response.setStatusCode(HttpStatus.BAD_REQUEST);
                return false;
            }
            try {
                since = Long.parseLong(rawSince.trim());
            } catch (NumberFormatException ex) {
                response.setStatusCode(HttpStatus.BAD_REQUEST);
                return false;
            }
            if (since < 0) {
                response.setStatusCode(HttpStatus.BAD_REQUEST);
                return false;
            }
        }

        Optional<Match> matchOpt = matchRepository.findById(trimmedMatchId);
        if (matchOpt.isEmpty()) {
            response.setStatusCode(HttpStatus.NOT_FOUND);
            return false;
        }

        Match match = matchOpt.get();
        if (since > match.getLastSeq()) {
            response.setStatusCode(HttpStatus.BAD_REQUEST);
            return false;
        }

        attributes.put(ATTR_MATCH_ID, trimmedMatchId);
        attributes.put(ATTR_SINCE, since);
        return true;
    }

    @Override
    public void afterHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler wsHandler,
            Exception exception
    ) {
        // No-op
    }
}
