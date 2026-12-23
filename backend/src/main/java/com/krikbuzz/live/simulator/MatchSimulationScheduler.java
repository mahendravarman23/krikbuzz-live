package com.krikbuzz.live.simulator;

import com.krikbuzz.live.config.SimulationProperties;
import com.krikbuzz.live.redis.RedisSimulatorLeaderService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Optional;

/**
 * Automatic ball-by-ball simulation scheduler for the always-live demo match.
 */
@Component
@ConditionalOnProperty(prefix = "app.simulator", name = "enabled", havingValue = "true", matchIfMissing = true)
public class MatchSimulationScheduler {

    private static final Logger log = LoggerFactory.getLogger(MatchSimulationScheduler.class);

    private final MatchSimulationService simulationService;
    private final SimulationProperties simulationProperties;
    private final Optional<RedisSimulatorLeaderService> leaderService;

    @Autowired
    public MatchSimulationScheduler(
            MatchSimulationService simulationService,
            SimulationProperties simulationProperties,
            Optional<RedisSimulatorLeaderService> leaderService
    ) {
        this.simulationService = simulationService;
        this.simulationProperties = simulationProperties;
        this.leaderService = leaderService;
    }

    public MatchSimulationScheduler(
            MatchSimulationService simulationService,
            SimulationProperties simulationProperties
    ) {
        this(simulationService, simulationProperties, Optional.empty());
    }

    @Scheduled(
            fixedDelayString = "${app.simulator.interval-ms:2000}",
            initialDelayString = "${app.simulator.interval-ms:2000}"
    )
    public void tick() {
        String matchId = simulationProperties.effectiveMatchId();
        if (leaderService.isPresent() && !leaderService.get().tryAcquireTickLease(matchId)) {
            return;
        }
        try {
            simulationService.simulateNextDelivery(matchId);
        } catch (Exception ex) {
            log.error("Simulator tick failed for match {}", matchId, ex);
        }
    }
}
