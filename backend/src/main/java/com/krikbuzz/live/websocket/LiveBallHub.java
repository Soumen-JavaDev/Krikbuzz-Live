package com.krikbuzz.live.websocket;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.ai.CommentaryResponse;
import com.krikbuzz.live.ball.BallRepository;
import com.krikbuzz.live.scoreboard.BallResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;
import java.net.URI;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Component
public class LiveBallHub extends TextWebSocketHandler {

    private final Object replayLock = new Object();
    private final Map<String, WebSocketSession> sessions = new ConcurrentHashMap<>();
    private final BallRepository ballRepository;
    private final ObjectMapper objectMapper;

    public LiveBallHub(BallRepository ballRepository, ObjectMapper objectMapper) {
        this.ballRepository = ballRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    public void afterConnectionEstablished(WebSocketSession session) throws Exception {
        String matchId = queryParameter(session.getUri(), "matchId");
        int since = parseSince(queryParameter(session.getUri(), "since"));
        if (matchId == null || matchId.isBlank()) {
            session.close(CloseStatus.BAD_DATA.withReason("matchId is required"));
            return;
        }

        synchronized (replayLock) {
            sessions.put(session.getId(), session);
            int replayThrough = ballRepository.findTopByMatchIdOrderBySeqDesc(matchId)
                    .map(ball -> ball.getSeq())
                    .orElse(0);
            for (BallResponse response : ballRepository
                    .findByMatchIdAndSeqGreaterThanAndSeqLessThanEqualOrderBySeqAsc(matchId, since, replayThrough)
                    .stream()
                    .map(BallResponse::from)
                    .toList()) {
                send(session, response);
            }
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessions.remove(session.getId());
    }

    public void broadcast(String matchId, BallResponse response) {
        broadcastEvent(matchId, response);
    }

    public void broadcastCommentary(String matchId, CommentaryResponse response) {
        broadcastEvent(matchId, response);
    }

    private void broadcastEvent(String matchId, Object response) {
        synchronized (replayLock) {
            for (Map.Entry<String, WebSocketSession> entry : new LinkedHashMap<>(sessions).entrySet()) {
                WebSocketSession session = entry.getValue();
                if (!session.isOpen() || !matchId.equals(queryParameter(session.getUri(), "matchId"))) {
                    if (!session.isOpen()) {
                        sessions.remove(entry.getKey());
                    }
                    continue;
                }
                send(session, response);
            }
        }
    }

    private void send(WebSocketSession session, Object response) {
        if (!session.isOpen()) {
            sessions.remove(session.getId());
            return;
        }
        try {
            session.sendMessage(new TextMessage(objectMapper.writeValueAsString(response)));
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Unable to serialize ball event", ex);
        } catch (IOException ex) {
            sessions.remove(session.getId());
            try {
                session.close(CloseStatus.SERVER_ERROR);
            } catch (IOException ignored) {
                // Session cleanup is best-effort.
            }
        }
    }

    private String queryParameter(URI uri, String name) {
        if (uri == null || uri.getRawQuery() == null) {
            return null;
        }
        for (String pair : uri.getRawQuery().split("&")) {
            String[] keyValue = pair.split("=", 2);
            if (keyValue.length == 2 && keyValue[0].equals(name)) {
                return java.net.URLDecoder.decode(keyValue[1], java.nio.charset.StandardCharsets.UTF_8);
            }
        }
        return null;
    }

    private int parseSince(String value) {
        try {
            int since = value == null ? 0 : Integer.parseInt(value);
            return Math.max(0, since);
        } catch (NumberFormatException ex) {
            return 0;
        }
    }
}
