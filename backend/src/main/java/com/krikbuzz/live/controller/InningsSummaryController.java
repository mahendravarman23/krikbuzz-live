package com.krikbuzz.live.controller;

import com.krikbuzz.live.ai.InningsSummaryService;
import com.krikbuzz.live.dto.AiInningsSummaryResponse;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * Public read endpoint for completed innings summaries: GET /api/matches/:id/summaries.
 */
@RestController
@RequestMapping("/api/matches/{id}/summaries")
public class InningsSummaryController {

    private final InningsSummaryService summaryService;

    public InningsSummaryController(InningsSummaryService summaryService) {
        this.summaryService = summaryService;
    }

    @GetMapping
    public ResponseEntity<Map<String, List<AiInningsSummaryResponse>>> getSummaries(
            @PathVariable("id") String matchId,
            @RequestParam(name = "limit", defaultValue = "6") int limit
    ) {
        return ResponseEntity.ok(Map.of("summaries", summaryService.getRecentSummaries(matchId, limit)));
    }
}
