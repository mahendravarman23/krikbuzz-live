package com.krikbuzz.live.controller;

import com.krikbuzz.live.repository.BallRepository;
import com.krikbuzz.live.repository.ChatMessageRepository;
import com.krikbuzz.live.repository.InningsRepository;
import com.krikbuzz.live.repository.InningsSummaryRepository;
import com.krikbuzz.live.repository.LeaderboardRepository;
import com.krikbuzz.live.repository.MatchCycleRepository;
import com.krikbuzz.live.repository.MatchRepository;
import com.krikbuzz.live.repository.PlayerRepository;
import com.krikbuzz.live.repository.PredictionRepository;
import com.krikbuzz.live.repository.UserRepository;
import com.krikbuzz.live.service.ChatService;
import com.krikbuzz.live.service.LeaderboardService;
import com.krikbuzz.live.service.MatchQueryService;
import com.krikbuzz.live.service.PredictionScoringService;
import com.krikbuzz.live.service.PredictionService;
import com.krikbuzz.live.simulator.MatchLifecycleService;
import com.krikbuzz.live.simulator.MatchSimulationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.forwardedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class HealthControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockitoBean
    private UserRepository userRepository;
    @MockitoBean
    private MatchRepository matchRepository;
    @MockitoBean
    private MatchCycleRepository matchCycleRepository;
    @MockitoBean
    private InningsRepository inningsRepository;
    @MockitoBean
    private InningsSummaryRepository inningsSummaryRepository;
    @MockitoBean
    private PlayerRepository playerRepository;
    @MockitoBean
    private BallRepository ballRepository;
    @MockitoBean
    private PredictionRepository predictionRepository;
    @MockitoBean
    private LeaderboardRepository leaderboardRepository;
    @MockitoBean
    private ChatMessageRepository chatMessageRepository;
    @MockitoBean
    private ChatService chatService;
    @MockitoBean
    private MatchQueryService matchQueryService;
    @MockitoBean
    private MatchSimulationService matchSimulationService;
    @MockitoBean
    private MatchLifecycleService matchLifecycleService;
    @MockitoBean
    private PredictionScoringService predictionScoringService;
    @MockitoBean
    private PredictionService predictionService;
    @MockitoBean
    private LeaderboardService leaderboardService;

    @Test
    void healthEndpointReturnsOkWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith("application/json"))
                .andExpect(content().json("{\"status\":\"ok\"}", true));
    }

    @Test
    void protectedRoutesRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/auth/me"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(post("/api/matches/demo/predictions"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void corsAllowsConfiguredLocalFrontendOrigin() throws Exception {
        mockMvc.perform(options("/api/health")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
    }

    @Test
    void corsRejectsUntrustedOrigin() throws Exception {
        mockMvc.perform(options("/api/health")
                        .header("Origin", "http://untrusted-origin.example")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isForbidden());
    }

    @Test
    void spaRoutesForwardWithoutAuthentication() throws Exception {
        mockMvc.perform(get("/login"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));

        mockMvc.perform(get("/signup"))
                .andExpect(status().isOk())
                .andExpect(forwardedUrl("/index.html"));
    }
}
