package com.krikbuzz.live.simulator;

import com.krikbuzz.live.dto.BallResponse;
import com.krikbuzz.live.entity.Innings;
import com.krikbuzz.live.entity.InningsStatus;
import com.krikbuzz.live.entity.Match;
import com.krikbuzz.live.entity.MatchCycle;
import com.krikbuzz.live.entity.MatchCycleStatus;
import com.krikbuzz.live.entity.User;
import com.krikbuzz.live.entity.UserRole;
import com.krikbuzz.live.entity.WicketType;
import com.krikbuzz.live.repository.BallRepository;
import com.krikbuzz.live.repository.InningsRepository;
import com.krikbuzz.live.repository.MatchCycleRepository;
import com.krikbuzz.live.repository.MatchRepository;
import com.krikbuzz.live.repository.UserRepository;
import com.krikbuzz.live.security.JwtTokenService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("postgres-it")
@EnabledIfEnvironmentVariable(named = "DB_PASSWORD", matches = ".+")
class MatchSimulationIntegrationTest {

    @Autowired
    private MatchSimulationService simulationService;
    @Autowired
    private MatchRepository matchRepository;
    @Autowired
    private MatchCycleRepository matchCycleRepository;
    @Autowired
    private InningsRepository inningsRepository;
    @Autowired
    private BallRepository ballRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @Autowired
    private JwtTokenService jwtTokenService;
    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private JdbcTemplate jdbcTemplate;

    @AfterEach
    void resetDemoMatchToSeededState() {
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

    @Test
    void completesTwoInningsAndTransitionsToNextCycleWithMonotonicSeq() {
        // Complete innings 1 via 10 wickets (scored 12 runs before all-out)
        simulationService.simulateNextDelivery("demo", BallOutcome.runs(6));
        simulationService.simulateNextDelivery("demo", BallOutcome.runs(6));
        for (int i = 0; i < 10; i++) {
            simulationService.simulateNextDelivery("demo", BallOutcome.wicket(WicketType.BOWLED));
        }

        Match afterInnings1 = matchRepository.findById("demo").orElseThrow();
        assertThat(afterInnings1.getCurrentCycle()).isEqualTo(1);
        assertThat(afterInnings1.getLastSeq()).isEqualTo(12L);

        MatchCycle cycle1 = matchCycleRepository.findByMatchIdAndCycleNumber("demo", 1).orElseThrow();
        Innings innings2 = inningsRepository.findByMatchCycleIdAndInningsNumber(cycle1.getId(), 2).orElseThrow();
        assertThat(innings2.getStatus()).isEqualTo(InningsStatus.IN_PROGRESS);
        assertThat(innings2.getTargetRuns()).isEqualTo(13);

        // Chase target (6 + 6 + 1 = 13) -> finishes innings 2 and starts cycle 2
        simulationService.simulateNextDelivery("demo", BallOutcome.runs(6));
        simulationService.simulateNextDelivery("demo", BallOutcome.runs(6));
        simulationService.simulateNextDelivery("demo", BallOutcome.runs(1));

        Match afterCycle1 = matchRepository.findById("demo").orElseThrow();
        assertThat(afterCycle1.getCurrentCycle()).isEqualTo(2);
        assertThat(afterCycle1.getLastSeq()).isEqualTo(15L);

        MatchCycle completedCycle1 = matchCycleRepository.findByMatchIdAndCycleNumber("demo", 1).orElseThrow();
        assertThat(completedCycle1.getStatus()).isEqualTo(MatchCycleStatus.COMPLETED);
        assertThat(completedCycle1.getResultSummary()).contains("Bengaluru Strikers won by 10 wickets");

        MatchCycle cycle2 = matchCycleRepository.findByMatchIdAndCycleNumber("demo", 2).orElseThrow();
        assertThat(cycle2.getStatus()).isEqualTo(MatchCycleStatus.LIVE);
        Innings cycle2Innings1 = inningsRepository.findByMatchCycleIdAndInningsNumber(cycle2.getId(), 1).orElseThrow();
        assertThat(cycle2Innings1.getStatus()).isEqualTo(InningsStatus.IN_PROGRESS);
        assertThat(ballRepository.count()).isEqualTo(15L);
    }

    @Test
    void failedTransactionRollsBackWithoutLeavingSequenceGaps() {
        BallResponse first = simulationService.simulateNextDelivery("demo", BallOutcome.runs(1));
        assertThat(first.seq()).isEqualTo(1L);

        assertThatThrownBy(() -> simulationService.simulateNextDelivery("demo", null))
                .isInstanceOf(RuntimeException.class);

        Match match = matchRepository.findById("demo").orElseThrow();
        assertThat(match.getLastSeq()).isEqualTo(1L);

        BallResponse next = simulationService.simulateNextDelivery("demo", BallOutcome.runs(4));
        assertThat(next.seq()).isEqualTo(2L);
    }

    @Test
    void concurrentDeliveriesMaintainStrictSequenceUniquenessAndConsistentTotals() throws Exception {
        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);

        List<Callable<BallResponse>> tasks = new ArrayList<>();
        for (int i = 0; i < threads; i++) {
            tasks.add(() -> {
                ready.countDown();
                start.await();
                return simulationService.simulateNextDelivery("demo", BallOutcome.runs(1));
            });
        }

        List<Future<BallResponse>> futures = new ArrayList<>();
        for (Callable<BallResponse> task : tasks) {
            futures.add(pool.submit(task));
        }
        ready.await();
        start.countDown();

        Set<Long> seqs = new HashSet<>();
        for (Future<BallResponse> future : futures) {
            seqs.add(future.get().seq());
        }
        pool.shutdown();

        assertThat(seqs).containsExactlyInAnyOrder(1L, 2L, 3L, 4L, 5L, 6L, 7L, 8L);
        Match match = matchRepository.findById("demo").orElseThrow();
        assertThat(match.getLastSeq()).isEqualTo(8L);
        Innings innings = inningsRepository
                .findByMatchCycleIdAndInningsNumber(UUID.fromString("33333333-3333-3333-3333-333333333301"), 1)
                .orElseThrow();
        assertThat(innings.getTotalRuns()).isEqualTo(8);
        assertThat(innings.getLegalBalls()).isEqualTo(8);
    }

    @Test
    void restReplayAndMatchEndpointsReturnConsistentSnapshotsAndEnforceRbac() throws Exception {
        // Empty replay initially
        mockMvc.perform(get("/api/matches/demo/balls"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balls").isArray())
                .andExpect(jsonPath("$.balls").isEmpty());

        // Unknown match -> 404
        mockMvc.perform(get("/api/matches/unknown-id/balls"))
                .andExpect(status().isNotFound());

        // Negative since -> 400
        mockMvc.perform(get("/api/matches/demo/balls?since=-1"))
                .andExpect(status().isBadRequest());

        // Guest -> 401, FAN -> 403, ADMIN -> 200
        mockMvc.perform(post("/api/matches/demo/simulate"))
                .andExpect(status().isUnauthorized());

        User fan = userRepository.saveAndFlush(new User(
                UUID.randomUUID(), "Fan", "simfan@example.com", passwordEncoder.encode("password-123"), UserRole.FAN
        ));
        User admin = userRepository.saveAndFlush(new User(
                UUID.randomUUID(), "Admin", "simadmin@example.com", passwordEncoder.encode("password-123"), UserRole.ADMIN
        ));
        String fanToken = jwtTokenService.generateToken(fan);
        String adminToken = jwtTokenService.generateToken(admin);

        mockMvc.perform(post("/api/matches/demo/simulate")
                        .header("Authorization", "Bearer " + fanToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/matches/demo/simulate")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.type").value("ball"))
                .andExpect(jsonPath("$.seq").value(1));

        simulationService.simulateNextDelivery("demo", BallOutcome.runs(4));

        mockMvc.perform(get("/api/matches/demo/balls?since=1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.balls.length()").value(1))
                .andExpect(jsonPath("$.balls[0].seq").value(2))
                .andExpect(jsonPath("$.balls[0].batterRuns").value(4));

        mockMvc.perform(get("/api/matches"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value("demo"));

        mockMvc.perform(get("/api/matches/demo"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value("demo"))
                .andExpect(jsonPath("$.lastSeq").value(2));
    }

    @Test
    void simulatorTickCompletesComfortablyWithinTwoSecondBudget() {
        long startNanos = System.nanoTime();
        int ticks = 20;
        for (int i = 0; i < ticks; i++) {
            simulationService.simulateNextDelivery("demo");
        }
        long elapsedMs = (System.nanoTime() - startNanos) / 1_000_000;
        double avgMs = (double) elapsedMs / ticks;
        System.out.printf("Measured simulator average tick time over %d ticks: %.2f ms (total %d ms)%n", ticks, avgMs, elapsedMs);
        assertThat(avgMs).isLessThan(500.0);
    }
}
