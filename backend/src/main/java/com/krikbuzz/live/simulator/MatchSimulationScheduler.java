package com.krikbuzz.live.simulator;

import com.krikbuzz.live.config.SimulationProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * Automatic ball-by-ball simulation scheduler for the always-live demo match.
 */
@Component
@ConditionalOnProperty(prefix = "app.simulator", name = "enabled", havingValue = "true", matchIfMissing = true)
public class MatchSimulationScheduler {

    private static final Logger log = LoggerFactory.getLogger(MatchSimulationScheduler.class);

    private final MatchSimulationService simulationService;
    private final SimulationProperties simulationProperties;

    public MatchSimulationScheduler(
            MatchSimulationService simulationService,
            SimulationProperties simulationProperties
    ) {
        this.simulationService = simulationService;
        this.simulationProperties = simulationProperties;
    }

    @Scheduled(
            fixedDelayString = "${app.simulator.interval-ms:2000}",
            initialDelayString = "${app.simulator.interval-ms:2000}"
    )
    public void tick() {
        try {
            simulationService.simulateNextDelivery(simulationProperties.effectiveMatchId());
        } catch (Exception ex) {
            log.error("Simulator tick failed for match {}", simulationProperties.effectiveMatchId(), ex);
        }
    }
}
