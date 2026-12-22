package com.krikbuzz.live.controller;

import com.krikbuzz.live.dto.ChatHistoryResponse;
import com.krikbuzz.live.dto.ChatMessageResponse;
import com.krikbuzz.live.dto.ChatRequest;
import com.krikbuzz.live.security.AuthenticatedUser;
import com.krikbuzz.live.service.ChatService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Fan chat endpoints: public approved history and authenticated moderated posting.
 */
@RestController
@RequestMapping("/api/matches/{id}/chat")
public class ChatController {

    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @GetMapping
    public ResponseEntity<ChatHistoryResponse> getChatHistory(
            @PathVariable("id") String matchId,
            @RequestParam(name = "limit", defaultValue = "50") int limit
    ) {
        return ResponseEntity.ok(chatService.getRecentApprovedMessages(matchId, limit));
    }

    @PostMapping
    public ResponseEntity<ChatMessageResponse> postChat(
            @PathVariable("id") String matchId,
            @AuthenticationPrincipal AuthenticatedUser principal,
            @Valid @RequestBody ChatRequest request
    ) {
        ChatMessageResponse created = chatService.postMessage(matchId, principal.getId(), request.text());
        return ResponseEntity.status(HttpStatus.CREATED).body(created);
    }
}
