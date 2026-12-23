package com.krikbuzz.live.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.config.CommentaryProperties;
import com.krikbuzz.live.entity.Ball;
import com.krikbuzz.live.entity.CommentaryStatus;
import com.krikbuzz.live.entity.Player;
import com.krikbuzz.live.repository.BallRepository;
import com.krikbuzz.live.repository.PlayerRepository;
import com.krikbuzz.live.websocket.CommentaryUpdatedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

/**
 * Grounded, batched AI commentary generation service.
 * Separates short DB claim/persist transactions from external Gemini API calls.
 */
@Service
@EnableConfigurationProperties(CommentaryProperties.class)
public class CommentaryService {

    private static final Logger log = LoggerFactory.getLogger(CommentaryService.class);

    private static final String SYSTEM_INSTRUCTION = """
            You are a factual cricket ball-by-ball commentator.
            For each delivery in the input JSON array, write exactly ONE short, natural cricket commentary sentence (max 180 characters) using ONLY the facts provided for that delivery.

            STRICT GROUNDING RULES:
            - Mention ONLY the batter, bowler, and dismissedPlayer (if wicket=true) from that ball's record.
            - Use ONLY numbers present in that ball's record (batterRuns, extraRuns, totalRuns, scoreAfter, wicketsAfter, oversDisplay, overNumber, deliveryNumber).
            - NEVER invent fielding positions (slip, mid-off, long-on, etc.), shot types, ball speeds (kmph/mph), pitch/weather conditions, crowd reactions, or player emotions.
            - Return one item per input seq, with no duplicate seq values and no extra seq values.
            """;

    private static final Map<String, Object> BATCH_RESPONSE_SCHEMA = Map.of(
            "type", "OBJECT",
            "properties", Map.of(
                    "items", Map.of(
                            "type", "ARRAY",
                            "items", Map.of(
                                    "type", "OBJECT",
                                    "properties", Map.of(
                                            "seq", Map.of("type", "INTEGER"),
                                            "commentary", Map.of("type", "STRING")
                                    ),
                                    "required", List.of("seq", "commentary")
                            )
                    )
            ),
            "required", List.of("items")
    );

    private final BallRepository ballRepository;
    private final PlayerRepository playerRepository;
    private final GeminiClient geminiClient;
    private final CommentaryValidator validator;
    private final CommentaryProperties properties;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher eventPublisher;

    public CommentaryService(
            BallRepository ballRepository,
            PlayerRepository playerRepository,
            GeminiClient geminiClient,
            CommentaryValidator validator,
            CommentaryProperties properties,
            ObjectMapper objectMapper,
            ApplicationEventPublisher eventPublisher
    ) {
        this.ballRepository = ballRepository;
        this.playerRepository = playerRepository;
        this.geminiClient = geminiClient;
        this.validator = validator;
        this.properties = properties;
        this.objectMapper = objectMapper;
        this.eventPublisher = eventPublisher;
    }

    @Transactional
    public ClaimedBatch claimNextPendingBatch(int maxBatchSize) {
        Instant now = Instant.now();
        Instant leaseCutoff = now.minusMillis(properties.effectiveClaimLeaseMs());
        List<UUID> candidateIds = ballRepository.findPendingIdsForClaim(
                leaseCutoff,
                PageRequest.of(0, Math.max(1, maxBatchSize))
        );
        if (candidateIds.isEmpty()) {
            return new ClaimedBatch(List.of(), Set.of());
        }

        int claimed = ballRepository.claimPendingBalls(candidateIds, now, leaseCutoff);
        if (claimed == 0) {
            return new ClaimedBatch(List.of(), Set.of());
        }

        List<Ball> balls = ballRepository.findBallsForCommentaryByIds(candidateIds);
        List<CommentaryInput> inputs = balls.stream()
                .map(CommentaryInput::from)
                .toList();
        Set<String> knownPlayers = playerRepository.findAll().stream()
                .map(Player::getName)
                .collect(Collectors.toSet());
        return new ClaimedBatch(inputs, knownPlayers);
    }

    /**
     * Calls Gemini outside any database transaction and validates every returned item
     * against the corresponding ball's stored facts.
     */
    public Map<Long, String> generateValidatedBatch(List<CommentaryInput> inputs, Set<String> knownPlayerNames) {
        if (inputs == null || inputs.isEmpty()) {
            return Map.of();
        }

        Map<Long, CommentaryInput> bySeq = new LinkedHashMap<>();
        List<Map<String, Object>> payloadItems = new ArrayList<>(inputs.size());
        for (CommentaryInput input : inputs) {
            bySeq.put(input.seq(), input);
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("seq", input.seq());
            item.put("oversDisplay", input.oversDisplay());
            item.put("overNumber", input.overNumber());
            item.put("deliveryNumber", input.deliveryNumber());
            item.put("batter", input.batter());
            item.put("bowler", input.bowler());
            item.put("batterRuns", input.batterRuns());
            item.put("extraRuns", input.extraRuns());
            item.put("extraType", input.extraType().name());
            item.put("totalRuns", input.totalRuns());
            item.put("legal", input.legal());
            item.put("wicket", input.wicket());
            if (input.wicket() && input.wicketType() != null) {
                item.put("wicketType", input.wicketType().name());
            }
            if (input.wicket() && input.dismissedPlayer() != null) {
                item.put("dismissedPlayer", input.dismissedPlayer());
            }
            item.put("scoreAfter", input.scoreAfter());
            item.put("wicketsAfter", input.wicketsAfter());
            payloadItems.add(item);
        }

        String userPayload;
        try {
            userPayload = objectMapper.writeValueAsString(payloadItems);
        } catch (Exception ex) {
            log.warn("Failed to serialize commentary batch payload");
            return Map.of();
        }

        String rawJson = geminiClient.generateStructuredJson(SYSTEM_INSTRUCTION, userPayload, BATCH_RESPONSE_SCHEMA);
        return parseAndValidateBatchResponse(rawJson, bySeq, knownPlayerNames);
    }

    public Map<Long, String> parseAndValidateBatchResponse(
            String rawJson,
            Map<Long, CommentaryInput> batchBySeq,
            Set<String> knownPlayerNames
    ) {
        Map<Long, String> validResults = new HashMap<>();
        Set<Long> seenSeqs = new HashSet<>();
        try {
            JsonNode root = objectMapper.readTree(rawJson);
            JsonNode items = root.path("items");
            if (!items.isArray()) {
                return Map.of();
            }

            for (JsonNode item : items) {
                if (!item.has("seq") || !item.get("seq").canConvertToLong() || !item.hasNonNull("commentary")) {
                    continue;
                }
                long seq = item.get("seq").asLong();
                if (!batchBySeq.containsKey(seq) || !seenSeqs.add(seq)) {
                    continue;
                }
                String candidate = item.get("commentary").asText("");
                CommentaryValidator.ValidationOutcome outcome = validator.validate(
                        batchBySeq.get(seq),
                        candidate,
                        knownPlayerNames
                );
                if (outcome.valid()) {
                    validResults.put(seq, outcome.normalizedCommentary());
                } else {
                    log.debug("Rejected AI commentary for seq {}: {}", seq, outcome.reason());
                }
            }
        } catch (Exception ex) {
            log.warn("Invalid JSON returned by AI commentary batch: {}", ex.getClass().getSimpleName());
            return Map.of();
        }
        return validResults;
    }

    @Transactional
    public PersistSummary persistBatchOutcomes(List<CommentaryInput> inputs, Map<Long, String> validBySeq) {
        Instant now = Instant.now();
        int maxAttempts = properties.effectiveMaxAttempts();
        int completed = 0;
        int failedOrRetried = 0;

        for (CommentaryInput input : inputs) {
            String commentary = validBySeq.get(input.seq());
            if (commentary != null) {
                int updated = ballRepository.markCommentaryReady(input.ballId(), commentary, now);
                if (updated > 0) {
                    completed++;
                    eventPublisher.publishEvent(new CommentaryUpdatedEvent(
                            input.matchId(),
                            input.seq(),
                            commentary,
                            CommentaryStatus.READY
                    ));
                }
            } else {
                ballRepository.recordCommentaryFailure(input.ballId(), maxAttempts, now);
                failedOrRetried++;
            }
        }
        return new PersistSummary(completed, failedOrRetried);
    }

    public record ClaimedBatch(List<CommentaryInput> inputs, Set<String> knownPlayerNames) {
    }

    public record PersistSummary(int completed, int failedOrRetried) {
    }
}
