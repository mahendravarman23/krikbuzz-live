package com.krikbuzz.live.service;

import com.krikbuzz.live.ai.ModerationResult;
import com.krikbuzz.live.ai.ModerationService;
import com.krikbuzz.live.dto.ChatHistoryResponse;
import com.krikbuzz.live.dto.ChatMessageResponse;
import com.krikbuzz.live.entity.ChatMessage;
import com.krikbuzz.live.entity.Match;
import com.krikbuzz.live.entity.ModerationStatus;
import com.krikbuzz.live.entity.User;
import com.krikbuzz.live.exception.ModerationRejectedException;
import com.krikbuzz.live.exception.RateLimitExceededException;
import com.krikbuzz.live.exception.ResourceNotFoundException;
import com.krikbuzz.live.repository.ChatMessageRepository;
import com.krikbuzz.live.repository.MatchRepository;
import com.krikbuzz.live.repository.UserRepository;
import com.krikbuzz.live.websocket.ChatCommittedEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

/**
 * Orchestrates chat input validation, sliding-window rate limiting,
 * external Gemini moderation (outside DB transactions), persistence, and after-commit broadcast.
 */
@Service
public class ChatService {

    public static final int MAX_CODE_POINTS = 500;
    public static final int DEFAULT_HISTORY_LIMIT = 50;

    private final MatchRepository matchRepository;
    private final UserRepository userRepository;
    private final ChatMessageRepository chatMessageRepository;
    private final ChatRateLimiter rateLimiter;
    private final ModerationService moderationService;
    private final ApplicationEventPublisher eventPublisher;
    private final TransactionTemplate transactionTemplate;

    public ChatService(
            MatchRepository matchRepository,
            UserRepository userRepository,
            ChatMessageRepository chatMessageRepository,
            ChatRateLimiter rateLimiter,
            ModerationService moderationService,
            ApplicationEventPublisher eventPublisher,
            TransactionTemplate transactionTemplate
    ) {
        this.matchRepository = matchRepository;
        this.userRepository = userRepository;
        this.chatMessageRepository = chatMessageRepository;
        this.rateLimiter = rateLimiter;
        this.moderationService = moderationService;
        this.eventPublisher = eventPublisher;
        this.transactionTemplate = transactionTemplate;
    }

    public ChatMessageResponse postMessage(String matchId, UUID userId, String rawText) {
        String text = validateAndNormalizeText(rawText);

        if (!matchRepository.existsById(matchId)) {
            throw new ResourceNotFoundException("Match not found: " + matchId);
        }

        ChatRateLimiter.Decision decision = rateLimiter.tryAcquire(userId);
        if (!decision.allowed()) {
            throw new RateLimitExceededException(
                    "Rate limit exceeded: maximum 5 messages per 10 seconds",
                    decision.retryAfterSeconds()
            );
        }

        // External Gemini call runs strictly outside any database transaction
        ModerationResult moderation = moderationService.moderateChatMessage(text);
        if (!moderation.allowed()) {
            throw new ModerationRejectedException("Message was rejected by community moderation");
        }

        return transactionTemplate.execute(status -> {
            Match match = matchRepository.findById(matchId)
                    .orElseThrow(() -> new ResourceNotFoundException("Match not found: " + matchId));
            User user = userRepository.findById(userId)
                    .orElseThrow(() -> new ResourceNotFoundException("User not found"));

            ChatMessage entity = new ChatMessage(
                    UUID.randomUUID(),
                    match,
                    user,
                    text,
                    ModerationStatus.APPROVED
            );
            ChatMessage saved = chatMessageRepository.saveAndFlush(entity);
            ChatMessageResponse response = ChatMessageResponse.from(saved);
            eventPublisher.publishEvent(new ChatCommittedEvent(matchId, response));
            return response;
        });
    }

    @Transactional(readOnly = true)
    public ChatHistoryResponse getRecentApprovedMessages(String matchId, int limit) {
        if (!matchRepository.existsById(matchId)) {
            throw new ResourceNotFoundException("Match not found: " + matchId);
        }
        int boundedLimit = Math.max(1, Math.min(limit, 100));
        List<ChatMessage> newestFirst = chatMessageRepository.findRecentApprovedByMatchId(
                matchId,
                PageRequest.of(0, boundedLimit)
        );
        List<ChatMessageResponse> chronological = new ArrayList<>(newestFirst.size());
        for (int i = newestFirst.size() - 1; i >= 0; i--) {
            chronological.add(ChatMessageResponse.from(newestFirst.get(i)));
        }
        return new ChatHistoryResponse(matchId, Collections.unmodifiableList(chronological));
    }

    public static String validateAndNormalizeText(String rawText) {
        if (rawText == null) {
            throw new IllegalArgumentException("Message text is required");
        }
        String trimmed = rawText.trim();
        if (trimmed.isEmpty()) {
            throw new IllegalArgumentException("Message cannot be empty");
        }
        int codePoints = trimmed.codePointCount(0, trimmed.length());
        if (codePoints > MAX_CODE_POINTS) {
            throw new IllegalArgumentException("Message must not exceed " + MAX_CODE_POINTS + " characters");
        }
        for (int i = 0; i < trimmed.length(); ) {
            int cp = trimmed.codePointAt(i);
            if (Character.isISOControl(cp) && cp != '\n') {
                throw new IllegalArgumentException("Message contains unsupported control characters");
            }
            i += Character.charCount(cp);
        }
        return trimmed;
    }
}
