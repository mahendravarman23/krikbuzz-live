package com.krikbuzz.live.controller;

import com.krikbuzz.live.dto.BallReplayResponse;
import com.krikbuzz.live.dto.BallResponse;
import com.krikbuzz.live.dto.MatchDetailResponse;
import com.krikbuzz.live.dto.MatchSummaryResponse;
import com.krikbuzz.live.service.MatchQueryService;
import com.krikbuzz.live.simulator.MatchSimulationService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * Public match scoreboard/replay endpoints and ADMIN-only manual simulation endpoint.
 */
@RestController
@RequestMapping("/api/matches")
public class MatchController {

    private final MatchQueryService matchQueryService;
    private final MatchSimulationService simulationService;

    public MatchController(
            MatchQueryService matchQueryService,
            MatchSimulationService simulationService
    ) {
        this.matchQueryService = matchQueryService;
        this.simulationService = simulationService;
    }

    @GetMapping
    public ResponseEntity<List<MatchSummaryResponse>> listMatches() {
        return ResponseEntity.ok(matchQueryService.listMatches());
    }

    @GetMapping("/{id}")
    public ResponseEntity<MatchDetailResponse> getMatch(@PathVariable("id") String id) {
        return ResponseEntity.ok(matchQueryService.getMatchDetail(id));
    }

    @GetMapping("/{id}/balls")
    public ResponseEntity<BallReplayResponse> getBalls(
            @PathVariable("id") String id,
            @RequestParam(name = "since", defaultValue = "0") long since
    ) {
        return ResponseEntity.ok(matchQueryService.getBallsSince(id, since));
    }

    @PostMapping("/{id}/simulate")
    @PreAuthorize("hasRole('ADMIN')")
    public ResponseEntity<BallResponse> simulateBall(@PathVariable("id") String id) {
        return ResponseEntity.ok(simulationService.simulateNextDelivery(id));
    }
}
