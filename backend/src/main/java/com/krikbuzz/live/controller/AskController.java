package com.krikbuzz.live.controller;

import com.krikbuzz.live.ai.AskService;
import com.krikbuzz.live.dto.AskRequest;
import com.krikbuzz.live.dto.AskResponse;
import com.krikbuzz.live.security.AuthenticatedUser;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Grounded Ask the Match endpoint: POST /api/matches/:id/ask.
 */
@RestController
@RequestMapping("/api/matches/{id}/ask")
public class AskController {

    private final AskService askService;

    public AskController(AskService askService) {
        this.askService = askService;
    }

    @PostMapping
    public ResponseEntity<AskResponse> askMatch(
            @PathVariable("id") String matchId,
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody AskRequest request
    ) {
        return ResponseEntity.ok(askService.ask(matchId, principal.getId(), request.question()));
    }
}
