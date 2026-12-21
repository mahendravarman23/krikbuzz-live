package com.krikbuzz.live;

import com.krikbuzz.live.repository.BallRepository;
import com.krikbuzz.live.repository.MatchRepository;
import com.krikbuzz.live.repository.UserRepository;
import com.krikbuzz.live.service.MatchQueryService;
import com.krikbuzz.live.simulator.MatchLifecycleService;
import com.krikbuzz.live.simulator.MatchSimulationService;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

@SpringBootTest
@ActiveProfiles("test")
class BackendApplicationTests {

    @MockitoBean
    private UserRepository userRepository;
    @MockitoBean
    private MatchRepository matchRepository;
    @MockitoBean
    private BallRepository ballRepository;
    @MockitoBean
    private MatchQueryService matchQueryService;
    @MockitoBean
    private MatchSimulationService matchSimulationService;
    @MockitoBean
    private MatchLifecycleService matchLifecycleService;

    @Test
    void contextLoads() {
    }
}
