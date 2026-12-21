package com.krikbuzz.live.websocket;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.dto.BallResponse;
import com.krikbuzz.live.entity.WicketType;
import com.krikbuzz.live.simulator.BallOutcome;
import com.krikbuzz.live.simulator.MatchSimulationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.net.URI;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("postgres-it")
@EnabledIfEnvironmentVariable(named = "DB_PASSWORD", matches = ".+")
class WebSocketIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private MatchSimulationService simulationService;

    @Autowired
    private MatchWebSocketHub hub;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private final List<WebSocketSession> openSessions = Collections.synchronizedList(new ArrayList<>());

    @AfterEach
    void cleanup() throws Exception {
        for (WebSocketSession session : openSessions) {
            if (session.isOpen()) {
                session.close();
            }
        }
        openSessions.clear();
        // Allow close callbacks to clean up registry
        Thread.sleep(100);
        hub.resetChannel("demo");

        jdbcTemplate.execute("DELETE FROM balls");
        jdbcTemplate.execute("DELETE FROM innings WHERE id <> '44444444-4444-4444-4444-444444444401'");
        jdbcTemplate.execute("DELETE FROM match_cycles WHERE id <> '33333333-3333-3333-3333-333333333301'");
        jdbcTemplate.execute("""
                UPDATE innings
                SET total_runs = 0,
                    wickets = 0,
                    legal_balls = 0,
                    striker_id = '22222222-2222-2222-2222-222222220101',
                    non_striker_id = '22222222-2222-2222-2222-222222220102',
                    current_bowler_id = '22222222-2222-2222-2222-222222220208',
                    previous_bowler_id = NULL,
                    next_batter_index = 2,
                    current_over_deliveries = 0,
                    target_runs = NULL,
                    status = 'IN_PROGRESS',
                    completed_at = NULL
                WHERE id = '44444444-4444-4444-4444-444444444401'
                """);
        jdbcTemplate.execute("""
                UPDATE match_cycles
                SET status = 'LIVE', completed_at = NULL, winner_team_id = NULL, result_summary = NULL
                WHERE id = '33333333-3333-3333-3333-333333333301'
                """);
        jdbcTemplate.execute("""
                UPDATE matches
                SET status = 'LIVE', current_cycle = 1, last_seq = 0
                WHERE id = 'demo'
                """);
    }

    private static final class RecordingClientHandler extends TextWebSocketHandler {
        final BlockingQueue<String> messages = new LinkedBlockingQueue<>();

        @Override
        protected void handleTextMessage(WebSocketSession session, TextMessage message) {
            messages.offer(message.getPayload());
        }
    }

    private WebSocketSession connectClient(String query, RecordingClientHandler handler) throws Exception {
        StandardWebSocketClient client = new StandardWebSocketClient();
        URI uri = URI.create("ws://localhost:" + port + "/ws?" + query);
        WebSocketSession session = client.execute(handler, null, uri).get(5, TimeUnit.SECONDS);
        openSessions.add(session);
        return session;
    }

    @Test
    void rejectsInvalidHandshakeQueries() {
        StandardWebSocketClient client = new StandardWebSocketClient();
        List<String> invalidQueries = List.of(
                "matchId=unknown&since=0",
                "matchId=demo&since=-1",
                "matchId=demo&since=notanumber",
                "matchId=demo&since=50",
                "matchId=demo&extra=bad",
                "since=0"
        );

        for (String query : invalidQueries) {
            URI uri = URI.create("ws://localhost:" + port + "/ws?" + query);
            assertThatThrownBy(() -> client.execute(new RecordingClientHandler(), null, uri).get(3, TimeUnit.SECONDS))
                    .isInstanceOf(Exception.class);
        }
    }

    @Test
    void broadcastsCommittedBallsToMultipleClientsAndCleansUpClosedSessions() throws Exception {
        RecordingClientHandler c1 = new RecordingClientHandler();
        RecordingClientHandler c2 = new RecordingClientHandler();

        WebSocketSession s1 = connectClient("matchId=demo&since=0", c1);
        connectClient("matchId=demo&since=0", c2);

        Thread.sleep(150);
        assertThat(hub.getActiveSessionCount("demo")).isEqualTo(2);

        // Rolled-back transaction must never broadcast
        assertThatThrownBy(() -> simulationService.simulateNextDelivery("demo", null))
                .isInstanceOf(RuntimeException.class);
        assertThat(c1.messages.poll(250, TimeUnit.MILLISECONDS)).isNull();

        simulationService.simulateNextDelivery("demo", BallOutcome.runs(4));
        simulationService.simulateNextDelivery("demo", BallOutcome.runs(1));

        for (RecordingClientHandler h : List.of(c1, c2)) {
            String msg1 = h.messages.poll(3, TimeUnit.SECONDS);
            String msg2 = h.messages.poll(3, TimeUnit.SECONDS);
            assertThat(msg1).isNotNull();
            assertThat(msg2).isNotNull();

            JsonNode n1 = objectMapper.readTree(msg1);
            JsonNode n2 = objectMapper.readTree(msg2);
            assertThat(n1.get("type").asText()).isEqualTo("ball");
            assertThat(n1.get("seq").asLong()).isEqualTo(1L);
            assertThat(n2.get("seq").asLong()).isEqualTo(2L);
            assertThat(n2.get("scoreAfter").asInt()).isEqualTo(5);
        }

        s1.close();
        Thread.sleep(200);
        assertThat(hub.getActiveSessionCount("demo")).isEqualTo(1);
    }

    @Test
    void replaysMissedBallsInOrderDuringConcurrentLiveSimulationWithoutDuplicatesOrGaps() throws Exception {
        for (int i = 0; i < 15; i++) {
            simulationService.simulateNextDelivery("demo", BallOutcome.runs(1));
        }

        RecordingClientHandler replayClient = new RecordingClientHandler();
        connectClient("matchId=demo&since=5", replayClient);

        // Concurrently simulate 5 more balls during replay-to-live handover
        CompletableFuture<Void> concurrentSim = CompletableFuture.runAsync(() -> {
            for (int i = 0; i < 5; i++) {
                simulationService.simulateNextDelivery("demo", BallOutcome.runs(2));
            }
        });
        concurrentSim.get(5, TimeUnit.SECONDS);

        List<Long> receivedSeqs = new ArrayList<>();
        for (int i = 0; i < 15; i++) {
            String payload = replayClient.messages.poll(3, TimeUnit.SECONDS);
            assertThat(payload).as("Expected ball #" + (i + 6)).isNotNull();
            receivedSeqs.add(objectMapper.readTree(payload).get("seq").asLong());
        }
        assertThat(replayClient.messages.poll(250, TimeUnit.MILLISECONDS)).isNull();
        assertThat(receivedSeqs).containsExactly(
                6L, 7L, 8L, 9L, 10L, 11L, 12L, 13L, 14L, 15L, 16L, 17L, 18L, 19L, 20L
        );
    }

    @Test
    void handlesOutOfOrderAfterCommitCallbackAndCycleTransitionWithoutSeqReset() throws Exception {
        RecordingClientHandler client = new RecordingClientHandler();
        connectClient("matchId=demo&since=0", client);
        Thread.sleep(150);

        // Complete cycle 1 (10 wickets innings 1, chase in innings 2)
        simulationService.simulateNextDelivery("demo", BallOutcome.runs(6));
        for (int i = 0; i < 10; i++) {
            simulationService.simulateNextDelivery("demo", BallOutcome.wicket(WicketType.BOWLED));
        }
        simulationService.simulateNextDelivery("demo", BallOutcome.runs(6));
        BallResponse cycleEnd = simulationService.simulateNextDelivery("demo", BallOutcome.runs(1));
        BallResponse cycle2First = simulationService.simulateNextDelivery("demo", BallOutcome.runs(4));

        List<Long> seqs = new ArrayList<>();
        for (int i = 0; i < 14; i++) {
            String payload = client.messages.poll(3, TimeUnit.SECONDS);
            assertThat(payload).isNotNull();
            JsonNode node = objectMapper.readTree(payload);
            seqs.add(node.get("seq").asLong());
            if (i == 13) {
                assertThat(node.get("cycle").asInt()).isEqualTo(2);
            }
        }
        assertThat(cycleEnd.cycle()).isEqualTo(1);
        assertThat(cycle2First.cycle()).isEqualTo(2);
        assertThat(seqs).containsExactly(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L, 9L, 10L, 11L, 12L, 13L, 14L);
    }
}
