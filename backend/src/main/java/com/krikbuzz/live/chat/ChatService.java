package com.krikbuzz.live.chat;

import com.krikbuzz.live.ai.ChatModerationService;
import com.krikbuzz.live.exception.ApiException;
import com.krikbuzz.live.match.MatchRepository;
import com.krikbuzz.live.security.UserPrincipal;
import com.krikbuzz.live.user.User;
import com.krikbuzz.live.user.UserRepository;
import com.krikbuzz.live.websocket.ChatMessageEvent;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import java.util.ArrayDeque;
import java.util.Comparator;
import java.util.Deque;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;

@Service
public class ChatService {
    private static final long WINDOW_MS = 10_000L;
    private static final int MAX_MESSAGES_PER_WINDOW = 5;

    private final MatchRepository matchRepository;
    private final ChatMessageRepository chatRepository;
    private final ChatModerationService moderationService;
    private final UserRepository userRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final ConcurrentHashMap<String, Deque<Long>> activity = new ConcurrentHashMap<>();

    public ChatService(
            MatchRepository matchRepository,
            ChatMessageRepository chatRepository,
            ChatModerationService moderationService,
            UserRepository userRepository,
            ApplicationEventPublisher eventPublisher
    ) {
        this.matchRepository = matchRepository;
        this.chatRepository = chatRepository;
        this.moderationService = moderationService;
        this.userRepository = userRepository;
        this.eventPublisher = eventPublisher;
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

        long now = System.currentTimeMillis();
        if (activity.size() > 500) {
            pruneStaleBuckets(now);
        }
        String key = principal.getId() + ":" + matchId;
        Deque<Long> timestamps = activity.computeIfAbsent(key, ignored -> new ArrayDeque<>());
        synchronized (timestamps) {
            while (!timestamps.isEmpty() && now - timestamps.peekFirst() > WINDOW_MS) {
                timestamps.removeFirst();
            }
            if (timestamps.size() >= MAX_MESSAGES_PER_WINDOW) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "Chat rate limit exceeded");
            }
            timestamps.addLast(now);
        }

        if (!moderationService.isAllowed(text)) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "Message blocked by moderation");
        }

        ChatMessageEntity saved = chatRepository.save(new ChatMessageEntity(matchId, principal.getId(), text));
        ChatMessageResponse response = new ChatMessageResponse(
                saved.getId(),
                saved.getUserId(),
                principal.getName(),
                saved.getText(),
                saved.getCreatedAt(),
                saved.getModerationStatus()
        );
        eventPublisher.publishEvent(new ChatMessageEvent("chat", matchId, response));
        return response;
    }

    public List<ChatMessageResponse> recentMessages(String matchId) {
        if (!matchRepository.existsById(matchId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "Match not found");
        }
        List<ChatMessageEntity> entities = chatRepository.findTop50ByMatchIdOrderByCreatedAtDesc(matchId);
        if (entities.isEmpty()) {
            return List.of();
        }
        Set<UUID> userIds = entities.stream()
                .map(ChatMessageEntity::getUserId)
                .collect(Collectors.toSet());
        Map<UUID, String> namesById = userRepository.findAllById(userIds).stream()
                .collect(Collectors.toMap(User::getId, User::getName, (a, b) -> a));

        return entities.stream()
                .map(message -> new ChatMessageResponse(
                        message.getId(),
                        message.getUserId(),
                        namesById.getOrDefault(message.getUserId(), "Unknown Fan"),
                        message.getText(),
                        message.getCreatedAt(),
                        message.getModerationStatus()
                ))
                .sorted(Comparator.comparing(ChatMessageResponse::createdAt))
                .toList();
    }

    private void pruneStaleBuckets(long now) {
        activity.entrySet().removeIf(entry -> {
            Deque<Long> q = entry.getValue();
            synchronized (q) {
                while (!q.isEmpty() && now - q.peekFirst() > WINDOW_MS) {
                    q.removeFirst();
                }
                return q.isEmpty();
            }
        });
    }
}
