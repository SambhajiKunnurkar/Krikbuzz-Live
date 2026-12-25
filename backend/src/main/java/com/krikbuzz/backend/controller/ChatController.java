package com.krikbuzz.backend.controller;

import com.krikbuzz.backend.model.ChatMessage;
import com.krikbuzz.backend.model.User;
import com.krikbuzz.backend.repository.ChatMessageRepository;
import com.krikbuzz.backend.repository.UserRepository;
import com.krikbuzz.backend.service.GeminiModerationService;
import com.krikbuzz.backend.websocket.MatchWebSocketHandler;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Collections;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/matches/{id}/chat")
@RequiredArgsConstructor
public class ChatController {

    private static final int MAX_MESSAGES = 5;
    private static final long WINDOW_MS = 10_000L;

    private final ChatMessageRepository chatMessageRepository;
    private final UserRepository userRepository;
    private final MatchWebSocketHandler webSocketHandler;
    private final GeminiModerationService moderationService;
    private final Map<Long, Deque<Long>> userMessageTimestamps = new ConcurrentHashMap<>();

    public record ChatRequest(
        @NotBlank @Size(max = 500) String text
    ) {}

    @GetMapping
    public Map<String, List<ChatMessage>> getRecentChat(@PathVariable String id) {
        List<ChatMessage> messages = chatMessageRepository.findTop50ByMatchIdOrderByCreatedAtDesc(id);
        Collections.reverse(messages);
        return Map.of("messages", messages);
    }

    @PostMapping
    public ResponseEntity<?> postChat(
        @PathVariable String id,
        @Valid @RequestBody ChatRequest req,
        Authentication authentication
    ) {
        Long userId = Long.parseLong(authentication.getName());

        if (!isAllowed(userId)) {
            return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .body(Map.of("error", "Rate limit exceeded: max 5 messages per 10 seconds"));
        }

        String text = req.text().trim();
        if (moderationService.isAbusive(text)) {
            return ResponseEntity.status(HttpStatus.UNPROCESSABLE_ENTITY)
                .body(Map.of("error", "Message flagged by moderation"));
        }

        User user = userRepository.findById(userId).orElse(null);
        String userName = user != null ? user.getName() : "Fan #" + userId;

        ChatMessage message = ChatMessage.builder()
            .matchId(id)
            .userId(userId)
            .userName(userName)
            .text(text)
            .createdAt(Instant.now())
            .build();

        ChatMessage saved = chatMessageRepository.save(message);

        webSocketHandler.broadcastJson(id, Map.of(
            "type", "chat",
            "id", saved.getId(),
            "matchId", saved.getMatchId(),
            "userId", saved.getUserId(),
            "userName", saved.getUserName(),
            "text", saved.getText(),
            "createdAt", saved.getCreatedAt().toString()
        ));

        return ResponseEntity.status(HttpStatus.CREATED).body(saved);
    }

    private boolean isAllowed(Long userId) {
        long now = System.currentTimeMillis();
        Deque<Long> timestamps = userMessageTimestamps.computeIfAbsent(userId, k -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && now - timestamps.peekFirst() > WINDOW_MS) {
                timestamps.pollFirst();
            }
            if (timestamps.size() >= MAX_MESSAGES) {
                return false;
            }
            timestamps.addLast(now);
            return true;
        }
    }
}