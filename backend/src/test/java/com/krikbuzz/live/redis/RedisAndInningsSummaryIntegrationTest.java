package com.krikbuzz.live.redis;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.ai.GeminiClient;
import com.krikbuzz.live.ai.InningsSummaryService;
import com.krikbuzz.live.dto.AiInningsSummaryResponse;
import com.krikbuzz.live.dto.BallResponse;
import com.krikbuzz.live.entity.ExtraType;
import com.krikbuzz.live.entity.Innings;
import com.krikbuzz.live.entity.InningsSummary;
import com.krikbuzz.live.repository.BallRepository;
import com.krikbuzz.live.repository.ChatMessageRepository;
import com.krikbuzz.live.repository.InningsRepository;
import com.krikbuzz.live.repository.InningsSummaryRepository;
import com.krikbuzz.live.repository.PredictionRepository;
import com.krikbuzz.live.repository.UserRepository;
import com.krikbuzz.live.service.ChatRateLimiter;
import com.krikbuzz.live.simulator.BallOutcome;
import com.krikbuzz.live.simulator.MatchSimulationService;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.handler.TextWebSocketHandler;
import redis.embedded.RedisServer;

import java.net.ServerSocket;
import java.time.Clock;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("postgres-it")
class RedisAndInningsSummaryIntegrationTest {

    private static RedisServer redisServer;
    private static int redisPort;

    @BeforeAll
    static void startEmbeddedRedis() throws Exception {
        try (ServerSocket socket = new ServerSocket(0)) {
            redisPort = socket.getLocalPort();
        }
        redisServer = new RedisServer(redisPort);
        redisServer.start();
    }

    @AfterAll
    static void stopEmbeddedRedis() throws Exception {
        if (redisServer != null) {
            redisServer.stop();
        }
    }

    @DynamicPropertySource
    static void redisProps(DynamicPropertyRegistry registry) {
        registry.add("app.redis.enabled", () -> "true");
        registry.add("app.redis.url", () -> "redis://localhost:" + redisPort);
        registry.add("app.ai.commentary.enabled", () -> "true");
    }

    @LocalServerPort
    private int port;

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private StringRedisTemplate redisTemplate;

    @Autowired
    private RedisHealthTracker healthTracker;

    @Autowired
    private RedisSimulatorLeaderService leaderService;

    @Autowired
    private MatchSimulationService simulationService;

    @Autowired
    private InningsSummaryService inningsSummaryService;

    @Autowired
    private InningsSummaryRepository inningsSummaryRepository;

    @Autowired
    private InningsRepository inningsRepository;

    @Autowired
    private BallRepository ballRepository;

    @Autowired
    private ChatMessageRepository chatMessageRepository;

    @Autowired
    private PredictionRepository predictionRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private GeminiClient geminiClient;

    @AfterEach
    void cleanup() {
        inningsSummaryRepository.deleteAll();
        chatMessageRepository.deleteAll();
        predictionRepository.deleteAll();
        ballRepository.deleteAll();
        jdbcTemplate.execute("DELETE FROM leaderboard");
        jdbcTemplate.execute("DELETE FROM innings WHERE innings_number > 1 OR match_cycle_id IN (SELECT id FROM match_cycles WHERE cycle_number > 1)");
        jdbcTemplate.execute("DELETE FROM match_cycles WHERE cycle_number > 1");
        jdbcTemplate.execute("""
                UPDATE innings SET
                    total_runs = 0,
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
                """);
        jdbcTemplate.execute("""
                UPDATE match_cycles SET
                    status = 'LIVE',
                    completed_at = NULL,
                    winner_team_id = NULL,
                    result_summary = NULL
                WHERE cycle_number = 1
                """);
        jdbcTemplate.execute("UPDATE matches SET current_cycle = 1, last_seq = 0, status = 'LIVE'");
        userRepository.deleteAll();
    }

    @Test
    void enforcesDistributedRedisRateLimitAcrossTwoLimiterInstancesAndLeaderLease() {
        UUID userId = UUID.randomUUID();
        ChatRateLimiter instanceA = new ChatRateLimiter(
                5, 10_000L, Clock.systemUTC(), Optional.of(redisTemplate), Optional.of(healthTracker));
        ChatRateLimiter instanceB = new ChatRateLimiter(
                5, 10_000L, Clock.systemUTC(), Optional.of(redisTemplate), Optional.of(healthTracker));

        assertThat(instanceA.tryAcquire(userId).allowed()).isTrue();
        assertThat(instanceB.tryAcquire(userId).allowed()).isTrue();
        assertThat(instanceA.tryAcquire(userId).allowed()).isTrue();
        assertThat(instanceB.tryAcquire(userId).allowed()).isTrue();
        assertThat(instanceA.tryAcquire(userId).allowed()).isTrue();

        ChatRateLimiter.Decision sixth = instanceB.tryAcquire(userId);
        assertThat(sixth.allowed()).isFalse();
        assertThat(sixth.retryAfterSeconds()).isGreaterThan(0);

        assertThat(leaderService.tryAcquireTickLease("demo")).isTrue();
    }

    @Test
    void receivesPeerRedisPubSubBallEventsOverWebSocketWithoutDuplicates() throws Exception {
        BallResponse simulated = simulationService.simulateNextDelivery("demo", new BallOutcome(4, 0, ExtraType.NONE, true, false, null));

        List<String> received = new CopyOnWriteArrayList<>();
        StandardWebSocketClient wsClient = new StandardWebSocketClient();
        WebSocketSession session = wsClient.execute(
                new TextWebSocketHandler() {
                    @Override
                    protected void handleTextMessage(WebSocketSession s, TextMessage message) {
                        received.add(message.getPayload());
                    }
                },
                "ws://localhost:" + port + "/ws?matchId=demo&since=" + simulated.seq()
        ).get(5, TimeUnit.SECONDS);

        try {
            // Simulate a peer instance publishing seq+1 after committing to DB
            BallResponse next = simulationService.simulateNextDelivery("demo", new BallOutcome(1, 0, ExtraType.NONE, true, false, null));
            RedisEventEnvelope peerEnvelope = new RedisEventEnvelope(
                    RedisEventEnvelope.EventType.BALL,
                    "peer-instance-id",
                    "demo",
                    next.seq(),
                    objectMapper.writeValueAsString(next)
            );
            redisTemplate.convertAndSend("krikbuzz:match:demo", objectMapper.writeValueAsString(peerEnvelope));

            long deadline = System.currentTimeMillis() + 3000;
            while (received.isEmpty() && System.currentTimeMillis() < deadline) {
                Thread.sleep(50);
            }

            assertThat(received).hasSize(1);
            assertThat(objectMapper.readTree(received.get(0)).get("seq").asLong()).isEqualTo(next.seq());
        } finally {
            session.close();
        }
    }

    @Test
    void generatesGroundedInningsSummaryIdempotentlyWithFallbackOnInvalidAiOutput() throws Exception {
        when(geminiClient.isConfigured()).thenReturn(true);
        BallResponse b1 = simulationService.simulateNextDelivery("demo", new BallOutcome(4, 0, ExtraType.NONE, true, false, null));
        Innings innings = inningsRepository.findAll().get(0);

        // 1. Invented number 999 rejected -> deterministic FALLBACK persisted
        when(geminiClient.generateStructuredJson(anyString(), anyString(), anyMap()))
                .thenReturn("{\"highlights\":[\"Score reached 999\",\"Great batting\",\"Nice bowling\"]}");

        AiInningsSummaryResponse fallbackSummary = inningsSummaryService.generateAndPersistSummary("demo", innings.getId());
        assertThat(fallbackSummary.source()).isEqualTo(InningsSummary.SummarySource.FALLBACK);
        assertThat(fallbackSummary.highlights()).hasSize(3);
        assertThat(fallbackSummary.highlights().get(0)).contains("4/0");

        // 2. Idempotency: second call returns existing summary without duplicating
        AiInningsSummaryResponse secondCall = inningsSummaryService.generateAndPersistSummary("demo", innings.getId());
        assertThat(secondCall.id()).isEqualTo(fallbackSummary.id());
        assertThat(inningsSummaryRepository.count()).isEqualTo(1);

        // 3. Public REST endpoint returns persisted summary
        MockMvc mockMvc = MockMvcBuilders.webAppContextSetup(context).apply(springSecurity()).build();
        mockMvc.perform(get("/api/matches/demo/summaries"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.summaries[0].source").value("FALLBACK"))
                .andExpect(jsonPath("$.summaries[0].highlights.length()").value(3));

        // 4. Valid AI highlights accepted on a fresh summary
        inningsSummaryRepository.deleteAll();
        when(geminiClient.generateStructuredJson(anyString(), anyString(), anyMap()))
                .thenReturn(objectMapper.writeValueAsString(java.util.Map.of(
                        "highlights", List.of(
                                "Mumbai Mavericks scored 4/0 in 0.1 overs.",
                                b1.batter() + " hit 4 runs off 1 ball.",
                                b1.bowler() + " conceded 4 runs in 0.1 overs."
                        )
                )));
        AiInningsSummaryResponse aiSummary = inningsSummaryService.generateAndPersistSummary("demo", innings.getId());
        assertThat(aiSummary.source()).isEqualTo(InningsSummary.SummarySource.AI);
        assertThat(aiSummary.highlights()).hasSize(3);
    }
}
