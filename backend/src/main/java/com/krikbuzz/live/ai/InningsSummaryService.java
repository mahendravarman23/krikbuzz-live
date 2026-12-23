package com.krikbuzz.live.ai;

import com.fasterxml.jackson.core.type.TypeReference;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.config.CommentaryProperties;
import com.krikbuzz.live.dto.AiInningsSummaryResponse;
import com.krikbuzz.live.dto.BatterStatsResponse;
import com.krikbuzz.live.dto.BowlerStatsResponse;
import com.krikbuzz.live.entity.Ball;
import com.krikbuzz.live.entity.CommentaryStatus;
import com.krikbuzz.live.entity.ExtraType;
import com.krikbuzz.live.entity.Innings;
import com.krikbuzz.live.entity.InningsSummary;
import com.krikbuzz.live.entity.Match;
import com.krikbuzz.live.entity.MatchCycle;
import com.krikbuzz.live.entity.Player;
import com.krikbuzz.live.exception.ResourceNotFoundException;
import com.krikbuzz.live.repository.BallRepository;
import com.krikbuzz.live.repository.InningsRepository;
import com.krikbuzz.live.repository.InningsSummaryRepository;
import com.krikbuzz.live.repository.MatchCycleRepository;
import com.krikbuzz.live.repository.MatchRepository;
import com.krikbuzz.live.repository.PlayerRepository;
import com.krikbuzz.live.simulator.CricketRulesEngine;
import com.krikbuzz.live.simulator.InningsCompletedEvent;
import com.krikbuzz.live.websocket.InningsSummaryUpdatedEvent;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/**
 * Generates grounded 3-highlight innings summaries asynchronously after innings completion.
 * Never invents player names or statistics; falls back to deterministic summary on AI failure.
 */
@Service
public class InningsSummaryService {

    private static final Logger log = LoggerFactory.getLogger(InningsSummaryService.class);
    private static final Pattern NUMBER_PATTERN = Pattern.compile("\\b\\d+\\b");

    private static final String SYSTEM_INSTRUCTION = """
            You are a factual cricket analyst summarizing a completed innings.
            Return EXACTLY 3 concise highlight bullet strings (each under 160 characters) using ONLY the stored JSON facts provided.
            STRICT RULES:
            - Mention ONLY player names and team names present in the input JSON.
            - Use ONLY numbers present in the input JSON (totals, wickets, fours, sixes, batter runs/balls, bowler wickets/runs).
            - NEVER invent venues, weather, emotions, strike rates not provided, or future predictions.
            """;

    private static final Map<String, Object> SUMMARY_SCHEMA = Map.of(
            "type", "OBJECT",
            "properties", Map.of(
                    "highlights", Map.of(
                            "type", "ARRAY",
                            "items", Map.of("type", "STRING")
                    )
            ),
            "required", List.of("highlights")
    );

    private final InningsSummaryRepository summaryRepository;
    private final MatchRepository matchRepository;
    private final MatchCycleRepository matchCycleRepository;
    private final InningsRepository inningsRepository;
    private final BallRepository ballRepository;
    private final PlayerRepository playerRepository;
    private final GeminiClient geminiClient;
    private final CommentaryProperties commentaryProperties;
    private final ObjectMapper objectMapper;
    private final ApplicationEventPublisher eventPublisher;
    private final TransactionTemplate readOnlyTx;
    private final TransactionTemplate writeTx;
    private final ExecutorService executor = Executors.newFixedThreadPool(2);

    public InningsSummaryService(
            InningsSummaryRepository summaryRepository,
            MatchRepository matchRepository,
            MatchCycleRepository matchCycleRepository,
            InningsRepository inningsRepository,
            BallRepository ballRepository,
            PlayerRepository playerRepository,
            GeminiClient geminiClient,
            CommentaryProperties commentaryProperties,
            ObjectMapper objectMapper,
            ApplicationEventPublisher eventPublisher,
            Optional<PlatformTransactionManager> transactionManager
    ) {
        this.summaryRepository = summaryRepository;
        this.matchRepository = matchRepository;
        this.matchCycleRepository = matchCycleRepository;
        this.inningsRepository = inningsRepository;
        this.ballRepository = ballRepository;
        this.playerRepository = playerRepository;
        this.geminiClient = geminiClient;
        this.commentaryProperties = commentaryProperties;
        this.objectMapper = objectMapper;
        this.eventPublisher = eventPublisher;
        if (transactionManager.isPresent()) {
            this.readOnlyTx = new TransactionTemplate(transactionManager.get());
            this.readOnlyTx.setReadOnly(true);
            this.writeTx = new TransactionTemplate(transactionManager.get());
            this.writeTx.setPropagationBehavior(TransactionDefinition.PROPAGATION_REQUIRES_NEW);
        } else {
            this.readOnlyTx = null;
            this.writeTx = null;
        }
    }

    @PreDestroy
    public void shutdown() {
        executor.shutdownNow();
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onInningsCompleted(InningsCompletedEvent event) {
        executor.execute(() -> {
            try {
                generateAndPersistSummary(event.matchId(), event.inningsId());
            } catch (Exception ex) {
                log.warn("Async innings summary generation failed for innings {}: {}", event.inningsId(), ex.getMessage());
            }
        });
    }

    @Transactional(readOnly = true)
    public List<AiInningsSummaryResponse> getRecentSummaries(String matchId, int limit) {
        if (!matchRepository.existsById(matchId)) {
            throw new ResourceNotFoundException("Match not found: " + matchId);
        }
        int bounded = Math.max(1, Math.min(limit, 20));
        return summaryRepository
                .findByMatchIdOrderByCycleNumberDescInningsNumberDesc(matchId, PageRequest.of(0, bounded))
                .stream()
                .map(s -> toDto(matchId, s))
                .toList();
    }

    public AiInningsSummaryResponse generateAndPersistSummary(String matchId, UUID inningsId) {
        Optional<InningsSummary> existing = summaryRepository.findByInningsId(inningsId);
        if (existing.isPresent()) {
            return toDto(matchId, existing.get());
        }

        InningsFacts facts = readOnlyTx != null
                ? readOnlyTx.execute(status -> loadInningsFacts(matchId, inningsId))
                : loadInningsFacts(matchId, inningsId);
        List<String> highlights = null;
        InningsSummary.SummarySource source = InningsSummary.SummarySource.FALLBACK;

        if (commentaryProperties.enabled() && geminiClient.isConfigured()) {
            try {
                String payloadJson = objectMapper.writeValueAsString(facts.toPromptMap());
                String raw = geminiClient.generateStructuredJson(SYSTEM_INSTRUCTION, payloadJson, SUMMARY_SCHEMA);
                List<String> candidate = parseAndValidateHighlights(raw, facts);
                if (candidate != null && candidate.size() == 3) {
                    highlights = candidate;
                    source = InningsSummary.SummarySource.AI;
                }
            } catch (Exception ex) {
                log.warn("AI innings summary unavailable for innings {}; using deterministic fallback", inningsId);
            }
        }

        if (highlights == null) {
            highlights = buildDeterministicFallback(facts);
            source = InningsSummary.SummarySource.FALLBACK;
        }

        final List<String> finalHighlights = highlights;
        final InningsSummary.SummarySource finalSource = source;
        return writeTx != null
                ? writeTx.execute(status -> persistIdempotently(facts, finalHighlights, finalSource))
                : persistIdempotently(facts, finalHighlights, finalSource);
    }

    @Transactional(readOnly = true)
    protected InningsFacts loadInningsFacts(String matchId, UUID inningsId) {
        Innings innings = inningsRepository.findById(inningsId)
                .orElseThrow(() -> new ResourceNotFoundException("Innings not found: " + inningsId));
        MatchCycle cycle = innings.getMatchCycle();
        List<Ball> balls = ballRepository.findByInningsIdWithPlayersOrderBySeqAsc(inningsId);

        Map<UUID, BatterStatsResponse> batters = aggregateBatters(balls);
        Map<UUID, BowlerStatsResponse> bowlers = aggregateBowlers(balls);
        int fours = (int) balls.stream().filter(b -> b.getBatterRuns() == 4).count();
        int sixes = (int) balls.stream().filter(b -> b.getBatterRuns() == 6).count();

        BatterStatsResponse topBatter = batters.values().stream()
                .max(Comparator.comparingInt(BatterStatsResponse::runs).thenComparing(BatterStatsResponse::ballsFaced))
                .orElse(null);
        BowlerStatsResponse bestBowler = bowlers.values().stream()
                .max(Comparator.comparingInt(BowlerStatsResponse::wickets)
                        .thenComparing(Comparator.comparingInt(BowlerStatsResponse::runsConceded).reversed()))
                .orElse(null);

        Set<String> allKnownPlayers = playerRepository.findAll().stream()
                .map(Player::getName)
                .collect(Collectors.toSet());

        return new InningsFacts(
                matchId,
                cycle.getId(),
                innings.getId(),
                cycle.getCycleNumber(),
                innings.getInningsNumber(),
                innings.getBattingTeam().getName(),
                innings.getBattingTeam().getShortName(),
                innings.getBowlingTeam().getName(),
                innings.getBowlingTeam().getShortName(),
                innings.getTotalRuns(),
                innings.getWickets(),
                innings.getLegalBalls(),
                CricketRulesEngine.formatOvers(innings.getLegalBalls()),
                innings.getTargetRuns(),
                fours,
                sixes,
                topBatter,
                bestBowler,
                allKnownPlayers
        );
    }

    @Transactional
    protected AiInningsSummaryResponse persistIdempotently(
            InningsFacts facts,
            List<String> highlights,
            InningsSummary.SummarySource source
    ) {
        Optional<InningsSummary> existing = summaryRepository.findByInningsId(facts.inningsId());
        if (existing.isPresent()) {
            return toDto(facts.matchId(), existing.get());
        }
        try {
            String highlightsJson = objectMapper.writeValueAsString(highlights);
            Match matchRef = matchRepository.getReferenceById(facts.matchId());
            MatchCycle cycleRef = matchCycleRepository.getReferenceById(facts.matchCycleId());
            Innings inningsRef = inningsRepository.getReferenceById(facts.inningsId());

            InningsSummary saved = summaryRepository.saveAndFlush(new InningsSummary(
                    UUID.randomUUID(),
                    matchRef,
                    cycleRef,
                    inningsRef,
                    facts.cycleNumber(),
                    facts.inningsNumber(),
                    facts.battingTeamShort(),
                    facts.totalRuns(),
                    facts.wickets(),
                    facts.oversDisplay(),
                    highlightsJson,
                    source,
                    CommentaryStatus.READY
            ));
            AiInningsSummaryResponse dto = toDto(facts.matchId(), saved);
            eventPublisher.publishEvent(new InningsSummaryUpdatedEvent(facts.matchId(), dto));
            return dto;
        } catch (DataIntegrityViolationException ex) {
            return summaryRepository.findByInningsId(facts.inningsId())
                    .map(s -> toDto(facts.matchId(), s))
                    .orElseThrow(() -> ex);
        } catch (Exception ex) {
            throw new IllegalStateException("Failed to persist innings summary", ex);
        }
    }

    List<String> parseAndValidateHighlights(String rawJson, InningsFacts facts) {
        try {
            JsonNode root = objectMapper.readTree(rawJson);
            JsonNode arr = root.path("highlights");
            if (!arr.isArray() || arr.size() != 3) {
                return null;
            }
            Set<Integer> allowedNums = facts.allowedNumbers();
            Set<String> allowedNames = facts.allowedPlayerNamesLower();
            List<String> out = new ArrayList<>(3);
            for (JsonNode n : arr) {
                if (!n.isTextual()) return null;
                String line = n.asText("").trim().replaceAll("\\s+", " ");
                if (line.isBlank() || line.length() > 180) return null;

                Matcher m = NUMBER_PATTERN.matcher(line);
                while (m.find()) {
                    int val = Integer.parseInt(m.group());
                    if (!allowedNums.contains(val)) {
                        return null;
                    }
                }
                String lower = line.toLowerCase(Locale.ROOT);
                for (String known : facts.allKnownPlayers()) {
                    String kLower = known.toLowerCase(Locale.ROOT);
                    if (!allowedNames.contains(kLower) && lower.contains(kLower)) {
                        return null;
                    }
                }
                out.add(line);
            }
            return out;
        } catch (Exception ex) {
            return null;
        }
    }

    List<String> buildDeterministicFallback(InningsFacts facts) {
        String h1 = String.format(
                "%s posted %d/%d in %s overs (%d fours, %d sixes) in Cycle %d Innings %d.",
                facts.battingTeamName(), facts.totalRuns(), facts.wickets(),
                facts.oversDisplay(), facts.fours(), facts.sixes(),
                facts.cycleNumber(), facts.inningsNumber()
        );
        String h2 = facts.topBatter() != null
                ? String.format("Top batter: %s scored %d runs off %d balls.",
                facts.topBatter().name(), facts.topBatter().runs(), facts.topBatter().ballsFaced())
                : String.format("No batting runs were scored for %s.", facts.battingTeamShort());
        String h3 = facts.bestBowler() != null
                ? String.format("Best bowler: %s took %d wickets for %d runs in %s overs.",
                facts.bestBowler().name(), facts.bestBowler().wickets(),
                facts.bestBowler().runsConceded(), facts.bestBowler().overs())
                : String.format("No bowling deliveries recorded for %s.", facts.bowlingTeamShort());
        return List.of(h1, h2, h3);
    }

    private AiInningsSummaryResponse toDto(String matchId, InningsSummary s) {
        List<String> highlights;
        try {
            highlights = objectMapper.readValue(s.getHighlightsJson(), new TypeReference<>() {});
        } catch (Exception ex) {
            highlights = List.of();
        }
        return new AiInningsSummaryResponse(
                "innings_summary",
                s.getId(),
                matchId,
                s.getCycleNumber(),
                s.getInningsNumber(),
                s.getBattingTeamShort(),
                s.getTotalRuns(),
                s.getWickets(),
                s.getOversDisplay(),
                highlights,
                s.getSource(),
                s.getCreatedAt()
        );
    }

    private Map<UUID, BatterStatsResponse> aggregateBatters(List<Ball> balls) {
        Map<UUID, int[]> acc = new LinkedHashMap<>();
        Map<UUID, String> names = new LinkedHashMap<>();
        for (Ball b : balls) {
            UUID id = b.getBatter().getId();
            names.putIfAbsent(id, b.getBatter().getName());
            int[] stats = acc.computeIfAbsent(id, k -> new int[4]);
            stats[0] += b.getBatterRuns();
            if (b.getExtraType() != ExtraType.WIDE) stats[1]++;
            if (b.getBatterRuns() == 4) stats[2]++;
            if (b.getBatterRuns() == 6) stats[3]++;
        }
        Map<UUID, BatterStatsResponse> out = new LinkedHashMap<>();
        acc.forEach((id, s) -> out.put(id, new BatterStatsResponse(id, names.get(id), s[0], s[1], s[2], s[3], 0.0, false, false)));
        return out;
    }

    private Map<UUID, BowlerStatsResponse> aggregateBowlers(List<Ball> balls) {
        Map<UUID, int[]> acc = new LinkedHashMap<>();
        Map<UUID, String> names = new LinkedHashMap<>();
        for (Ball b : balls) {
            UUID id = b.getBowler().getId();
            names.putIfAbsent(id, b.getBowler().getName());
            int[] stats = acc.computeIfAbsent(id, k -> new int[3]);
            if (b.isLegal()) stats[0]++;
            int conceded = b.getBatterRuns();
            if (b.getExtraType() == ExtraType.WIDE || b.getExtraType() == ExtraType.NO_BALL) {
                conceded += b.getExtraRuns();
            }
            stats[1] += conceded;
            if (b.isWicket()) stats[2]++;
        }
        Map<UUID, BowlerStatsResponse> out = new LinkedHashMap<>();
        acc.forEach((id, s) -> out.put(id, new BowlerStatsResponse(
                id, names.get(id), CricketRulesEngine.formatOvers(s[0]), s[0], s[1], s[2], 0.0, false)));
        return out;
    }

    public record InningsFacts(
            String matchId,
            UUID matchCycleId,
            UUID inningsId,
            int cycleNumber,
            int inningsNumber,
            String battingTeamName,
            String battingTeamShort,
            String bowlingTeamName,
            String bowlingTeamShort,
            int totalRuns,
            int wickets,
            int legalBalls,
            String oversDisplay,
            Integer targetRuns,
            int fours,
            int sixes,
            BatterStatsResponse topBatter,
            BowlerStatsResponse bestBowler,
            Set<String> allKnownPlayers
    ) {
        Map<String, Object> toPromptMap() {
            Map<String, Object> map = new LinkedHashMap<>();
            map.put("cycle", cycleNumber);
            map.put("innings", inningsNumber);
            map.put("battingTeam", battingTeamName);
            map.put("bowlingTeam", bowlingTeamName);
            map.put("totalRuns", totalRuns);
            map.put("wickets", wickets);
            map.put("overs", oversDisplay);
            map.put("fours", fours);
            map.put("sixes", sixes);
            if (targetRuns != null) map.put("targetRuns", targetRuns);
            if (topBatter != null) {
                map.put("topBatter", Map.of("name", topBatter.name(), "runs", topBatter.runs(), "balls", topBatter.ballsFaced()));
            }
            if (bestBowler != null) {
                map.put("bestBowler", Map.of("name", bestBowler.name(), "wickets", bestBowler.wickets(), "runsConceded", bestBowler.runsConceded(), "overs", bestBowler.overs()));
            }
            return map;
        }

        Set<Integer> allowedNumbers() {
            Set<Integer> nums = new HashSet<>();
            nums.add(cycleNumber);
            nums.add(inningsNumber);
            nums.add(totalRuns);
            nums.add(wickets);
            nums.add(legalBalls);
            nums.add(legalBalls / 6);
            nums.add(legalBalls % 6);
            nums.add(fours);
            nums.add(sixes);
            if (targetRuns != null) nums.add(targetRuns);
            if (topBatter != null) {
                nums.add(topBatter.runs());
                nums.add(topBatter.ballsFaced());
            }
            if (bestBowler != null) {
                nums.add(bestBowler.wickets());
                nums.add(bestBowler.runsConceded());
                nums.add(bestBowler.legalBalls() / 6);
                nums.add(bestBowler.legalBalls() % 6);
            }
            return nums;
        }

        Set<String> allowedPlayerNamesLower() {
            Set<String> names = new HashSet<>();
            if (topBatter != null) names.add(topBatter.name().toLowerCase(Locale.ROOT));
            if (bestBowler != null) names.add(bestBowler.name().toLowerCase(Locale.ROOT));
            return names;
        }
    }
}
