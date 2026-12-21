package com.krikbuzz.live.service;

import com.krikbuzz.live.dto.BallResponse;
import com.krikbuzz.live.dto.CreatePredictionRequest;
import com.krikbuzz.live.dto.PredictionResponse;
import com.krikbuzz.live.entity.Prediction;
import com.krikbuzz.live.entity.PredictionStatus;
import com.krikbuzz.live.entity.User;
import com.krikbuzz.live.entity.UserRole;
import com.krikbuzz.live.entity.WicketType;
import com.krikbuzz.live.exception.PredictionConflictException;
import com.krikbuzz.live.repository.LeaderboardRepository;
import com.krikbuzz.live.repository.PredictionRepository;
import com.krikbuzz.live.repository.UserRepository;
import com.krikbuzz.live.security.JwtTokenService;
import com.krikbuzz.live.simulator.BallOutcome;
import com.krikbuzz.live.simulator.MatchSimulationService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("postgres-it")
@EnabledIfEnvironmentVariable(named = "DB_PASSWORD", matches = ".+")
class PredictionAndLeaderboardIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private PredictionService predictionService;
    @Autowired
    private MatchSimulationService simulationService;
    @Autowired
    private PredictionRepository predictionRepository;
    @Autowired
    private LeaderboardRepository leaderboardRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private JwtTokenService jwtTokenService;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void resetDatabase() {
        jdbcTemplate.execute("DELETE FROM predictions");
        jdbcTemplate.execute("DELETE FROM leaderboard");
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
        userRepository.deleteAll();
    }

    private User createFan(String name, String email) {
        return userRepository.saveAndFlush(new User(
                UUID.randomUUID(),
                name,
                email,
                passwordEncoder.encode("password-123"),
                UserRole.FAN
        ));
    }

    @Test
    void enforcesAuthValidationDuplicateAndOverWindowViaHttp() throws Exception {
        // Guest -> 401
        mockMvc.perform(post("/api/matches/demo/predictions")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"innings":1,"over":1,"bucket":"6-10"}
                                """))
                .andExpect(status().isUnauthorized());

        User fan = createFan("Alice Fan", "alice@example.com");
        String token = jwtTokenService.generateToken(fan);

        // Unknown match -> 404
        mockMvc.perform(post("/api/matches/unknown/predictions")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"innings":1,"over":1,"bucket":"6-10"}
                                """))
                .andExpect(status().isNotFound());

        // Invalid bucket -> 400
        mockMvc.perform(post("/api/matches/demo/predictions")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"innings":1,"over":1,"bucket":"100+"}
                                """))
                .andExpect(status().isBadRequest());

        // Valid submission before ball 1 -> 201
        mockMvc.perform(post("/api/matches/demo/predictions")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"innings":1,"over":1,"bucket":"6-10"}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andExpect(jsonPath("$.over").value(1))
                .andExpect(jsonPath("$.bucket").value("6-10"));

        // Duplicate -> 409
        mockMvc.perform(post("/api/matches/demo/predictions")
                        .header("Authorization", "Bearer " + token)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"innings":1,"over":1,"bucket":"0-5"}
                                """))
                .andExpect(status().isConflict());

        // Wide as first delivery locks over 1 and opens over 2
        simulationService.simulateNextDelivery("demo", BallOutcome.wide());

        User bob = createFan("Bob Fan", "bob@example.com");
        String bobToken = jwtTokenService.generateToken(bob);

        mockMvc.perform(post("/api/matches/demo/predictions")
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"innings":1,"over":1,"bucket":"6-10"}
                                """))
                .andExpect(status().isConflict());

        mockMvc.perform(post("/api/matches/demo/predictions")
                        .header("Authorization", "Bearer " + bobToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"innings":1,"over":2,"bucket":"0-5"}
                                """))
                .andExpect(status().isCreated());
    }

    @Test
    void scoresOverWithExtrasUpdatesLeaderboardAndVoidsIncompleteOver() throws Exception {
        User alice = createFan("Alice", "alice2@example.com");
        User bob = createFan("Bob", "bob2@example.com");

        // Over 1: Alice predicts "6-10" (10 pts), Bob predicts "0-5" (3 pts)
        predictionService.submitPrediction("demo", alice.getId(), new CreatePredictionRequest(1, 1, "6-10", 1));
        predictionService.submitPrediction("demo", bob.getId(), new CreatePredictionRequest(1, 1, "0-5", 1));

        // Deliveries in Over 1: 1 + 4 + wide(1) + W + 2 + 1 + W = 9 runs ("6-10"), 6 legal balls, 2 wickets
        simulationService.simulateNextDelivery("demo", BallOutcome.runs(1));
        Prediction lockedAlice = predictionRepository.findAll().stream()
                .filter(p -> p.getUser().getId().equals(alice.getId()))
                .findFirst().orElseThrow();
        assertThat(lockedAlice.getStatus()).isEqualTo(PredictionStatus.LOCKED);

        simulationService.simulateNextDelivery("demo", BallOutcome.runs(4));
        simulationService.simulateNextDelivery("demo", BallOutcome.wide());
        simulationService.simulateNextDelivery("demo", BallOutcome.wicket(WicketType.BOWLED));
        simulationService.simulateNextDelivery("demo", BallOutcome.runs(2));
        BallResponse fifthLegal = simulationService.simulateNextDelivery("demo", BallOutcome.runs(1));
        assertThat(fifthLegal.leaderboardChanged()).isFalse();

        // Predict Over 2 before Over 2 starts, then complete Over 1
        predictionService.submitPrediction("demo", alice.getId(), new CreatePredictionRequest(1, 2, "0-5", 1));

        BallResponse sixthLegal = simulationService.simulateNextDelivery("demo", BallOutcome.wicket(WicketType.CAUGHT));
        assertThat(sixthLegal.leaderboardChanged()).isTrue();

        // Bowl 5 legal wickets in Over 2 (Wait: 2 + 8 = 10 wickets? Wait: we only had 2 wickets in Over 1, so 8 wickets left -> 6 in Over 2 + 2 in Over 3).
        // Actually, let's predict Over 3 instead, OR have 5 wickets in Over 1? No, Over 3 is NOT open yet.
        // To make Over 2 incomplete: bowl 5 wickets in Over 2? Only if 5 wickets already fell in Over 1!
        // Instead, predict Over 3? No, Over 3 opens when Over 2 starts! So let's start Over 2 (1 wicket), predict Over 3, and bowl 7 more wickets (all out in Over 3 mid-over -> Over 3 is VOID)!
        simulationService.simulateNextDelivery("demo", BallOutcome.wicket(WicketType.BOWLED));
        predictionService.submitPrediction("demo", alice.getId(), new CreatePredictionRequest(1, 3, "0-5", 1));
        for (int i = 0; i < 7; i++) {
            simulationService.simulateNextDelivery("demo", BallOutcome.wicket(WicketType.BOWLED));
        }

        List<Prediction> alicePreds = predictionRepository.findAll().stream()
                .filter(p -> p.getUser().getId().equals(alice.getId()))
                .toList();
        assertThat(alicePreds).anySatisfy(p -> {
            assertThat(p.getOverNumber()).isEqualTo(1);
            assertThat(p.getStatus()).isEqualTo(PredictionStatus.SCORED);
            assertThat(p.getActualRuns()).isEqualTo(9);
            assertThat(p.getAwardedPoints()).isEqualTo(10);
        });
        assertThat(alicePreds).anySatisfy(p -> {
            assertThat(p.getOverNumber()).isEqualTo(3);
            assertThat(p.getStatus()).isEqualTo(PredictionStatus.VOID);
            assertThat(p.getAwardedPoints()).isNull();
        });

        // Public leaderboard excludes VOID predictions (Over 3) and never exposes email
        mockMvc.perform(get("/api/matches/demo/leaderboard"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.leaderboard[0].name").value("Alice"))
                .andExpect(jsonPath("$.leaderboard[0].totalPoints").value(20))
                .andExpect(jsonPath("$.leaderboard[0].predictionsCount").value(2))
                .andExpect(jsonPath("$.leaderboard[0].correctPredictions").value(2))
                .andExpect(jsonPath("$.leaderboard[0].email").doesNotExist())
                .andExpect(jsonPath("$.leaderboard[1].name").value("Bob"))
                .andExpect(jsonPath("$.leaderboard[1].totalPoints").value(3));
    }

    @Test
    void concurrentDuplicatePredictionsAndSimultaneousFirstDeliveryRemainConsistent() throws Exception {
        User fan = createFan("Race Fan", "race@example.com");
        ExecutorService pool = Executors.newFixedThreadPool(4);
        CountDownLatch ready = new CountDownLatch(4);
        CountDownLatch start = new CountDownLatch(1);

        List<Callable<Boolean>> dupTasks = new ArrayList<>();
        for (int i = 0; i < 4; i++) {
            dupTasks.add(() -> {
                ready.countDown();
                start.await();
                try {
                    predictionService.submitPrediction("demo", fan.getId(), new CreatePredictionRequest(1, 1, "6-10", 1));
                    return true;
                } catch (PredictionConflictException ex) {
                    return false;
                }
            });
        }

        List<Future<Boolean>> results = new ArrayList<>();
        for (Callable<Boolean> t : dupTasks) results.add(pool.submit(t));
        ready.await();
        start.countDown();

        int successes = 0;
        for (Future<Boolean> f : results) {
            if (f.get()) successes++;
        }
        assertThat(successes).isEqualTo(1);

        // Simultaneous prediction for Over 2 + first delivery of Over 1 (Wait: Over 2 is open now after 0 deliveries? No, Over 1 is open; complete Over 1 first)
        for (int i = 0; i < 6; i++) {
            simulationService.simulateNextDelivery("demo", BallOutcome.dot());
        }

        User race2 = createFan("Race Two", "race2@example.com");
        CountDownLatch ready2 = new CountDownLatch(2);
        CountDownLatch start2 = new CountDownLatch(1);

        Future<String> predFuture = pool.submit(() -> {
            ready2.countDown();
            start2.await();
            try {
                PredictionResponse r = predictionService.submitPrediction("demo", race2.getId(), new CreatePredictionRequest(1, 2, "0-5", 1));
                return "ACCEPTED:" + r.id();
            } catch (PredictionConflictException ex) {
                return "REJECTED";
            }
        });
        Future<BallResponse> ballFuture = pool.submit(() -> {
            ready2.countDown();
            start2.await();
            return simulationService.simulateNextDelivery("demo", BallOutcome.runs(1));
        });

        ready2.await();
        start2.countDown();

        String predOutcome = predFuture.get();
        ballFuture.get();
        pool.shutdown();

        if (predOutcome.startsWith("ACCEPTED:")) {
            UUID predId = UUID.fromString(predOutcome.substring("ACCEPTED:".length()));
            Prediction saved = predictionRepository.findById(predId).orElseThrow();
            assertThat(saved.getStatus()).isEqualTo(PredictionStatus.LOCKED);
        } else {
            assertThat(predOutcome).isEqualTo("REJECTED");
        }
    }
}
