package com.krikbuzz.live.chat;

import com.krikbuzz.live.ai.ChatModerationService;
import com.krikbuzz.live.exception.ApiException;
import com.krikbuzz.live.match.MatchRepository;
import com.krikbuzz.live.security.UserPrincipal;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class ChatService {
    private final MatchRepository matchRepository;
    private final ChatMessageRepository chatRepository;
    private final ChatModerationService moderationService;
    private final ConcurrentHashMap<String, Deque<Long>> activity = new ConcurrentHashMap<>();

    public ChatService(
            MatchRepository matchRepository,
            ChatMessageRepository chatRepository,
            ChatModerationService moderationService
    ) {
        this.matchRepository = matchRepository;
        this.chatRepository = chatRepository;
        this.moderationService = moderationService;
    }

    public ChatMessageResponse send(String matchId, ChatRequest request, UserPrincipal principal) {
        if (!matchRepository.existsById(matchId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Match not found");
        }
        if (request == null || request.text() == null || request.text().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Chat message is required");
        }
        String text = request.text().trim();
        if (text.length() > 500) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Chat message must not exceed 500 characters");
        }

        if (!moderationService.isAllowed(text)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "Message blocked by moderation");
        }

        long now = System.currentTimeMillis();
        String key = principal.getId() + ":" + matchId;
        Deque<Long> timestamps = activity.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && now - timestamps.peekFirst() > 10_000) {
                timestamps.removeFirst();
            }
            if (timestamps.size() >= 5) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Chat rate limit exceeded");
            }
            timestamps.addLast(now);
        }

        ChatMessageEntity saved = chatRepository.save(new ChatMessageEntity(matchId, principal.getId(), text));
        return new ChatMessageResponse(
                saved.getId(),
                saved.getUserId(),
                principal.getName(),
                saved.getText(),
                saved.getCreatedAt(),
                saved.getModerationStatus()
        );
    }
}
