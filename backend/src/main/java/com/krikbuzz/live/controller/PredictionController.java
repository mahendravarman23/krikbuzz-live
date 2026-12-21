package com.krikbuzz.live.controller;

import com.krikbuzz.live.dto.CreatePredictionRequest;
import com.krikbuzz.live.dto.PredictionResponse;
import com.krikbuzz.live.dto.UserPredictionsResponse;
import com.krikbuzz.live.security.AuthenticatedUser;
import com.krikbuzz.live.service.PredictionService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Authenticated fan prediction endpoints.
 */
@RestController
@RequestMapping("/api/matches/{id}/predictions")
public class PredictionController {

    private final PredictionService predictionService;

    public PredictionController(PredictionService predictionService) {
        this.predictionService = predictionService;
    }

    @PostMapping
    public ResponseEntity<PredictionResponse> submitPrediction(
            @PathVariable("id") String matchId,
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody CreatePredictionRequest request
    ) {
        PredictionResponse created = predictionService.submitPrediction(matchId, principal.getId(), request);
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }

    @GetMapping("/me")
    public ResponseEntity<UserPredictionsResponse> getMyPredictions(
            @PathVariable("id") String matchId,
            @AuthenticationPrincipal AuthenticatedUser principal
    ) {
        return ResponseEntity.ok(predictionService.getUserPredictions(matchId, principal.getId()));
    }
}
