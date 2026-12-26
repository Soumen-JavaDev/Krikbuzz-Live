package com.krikbuzz.live.websocket;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.ai.CommentaryResponse;
import com.krikbuzz.live.ai.InningsSummaryResponse;
import com.krikbuzz.live.ball.BallRepository;
import com.krikbuzz.live.scoreboard.BallResponse;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;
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
    private final Map<String, SessionSubscription> sessions = new ConcurrentHashMap<>();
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
            int replayThrough = ballRepository.findTopByMatchIdOrderBySeqDesc(matchId)
                    .map(ball -> ball.getSeq())
                    .orElse(0);
            int replayAfter = Math.min(since, replayThrough);
            SessionSubscription subscription = new SessionSubscription(session, matchId, replayAfter);
            sessions.put(session.getId(), subscription);
            for (BallResponse response : ballRepository
                    .findByMatchIdAndSeqGreaterThanAndSeqLessThanEqualOrderBySeqAsc(
                            matchId, replayAfter, replayThrough)
                    .stream()
                    .map(BallResponse::from)
                    .toList()) {
                sendBall(subscription, response);
            }
        }
    }

    @Override
    public void afterConnectionClosed(WebSocketSession session, CloseStatus status) {
        sessions.remove(session.getId());
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onBallRecorded(BallRecordedEvent event) {
        broadcastBall(event.matchId(), event.ball());
    }

    public void broadcastCommentary(String matchId, CommentaryResponse response) {
        broadcastEvent(matchId, response);
    }

    public void broadcastInningsSummary(String matchId, InningsSummaryResponse response) {
        broadcastEvent(matchId, response);
    }

    @EventListener
    public void onChatMessage(ChatMessageEvent event) {
        broadcastEvent(event.matchId(), event);
    }

    public int connectedSessionCount(String matchId) {
        return (int) sessions.values().stream()
                .filter(s -> s.session().isOpen() && matchId.equals(s.matchId()))
                .count();
    }

    private void broadcastBall(String matchId, BallResponse ball) {
        synchronized (replayLock) {
            for (Map.Entry<String, SessionSubscription> entry : new LinkedHashMap<>(sessions).entrySet()) {
                SessionSubscription subscription = entry.getValue();
                if (!subscription.session().isOpen()) {
                    sessions.remove(entry.getKey());
                } else if (matchId.equals(subscription.matchId())) {
                    sendBall(subscription, ball);
                }
            }
        }
    }

    private void sendBall(SessionSubscription subscription, BallResponse ball) {
        if (ball.seq() <= subscription.lastSequence()) {
            return;
        }
        if (send(subscription.session(), ball)) {
            subscription.setLastSequence(ball.seq());
        }
    }

    private void broadcastEvent(String matchId, Object response) {
        synchronized (replayLock) {
            for (Map.Entry<String, SessionSubscription> entry : new LinkedHashMap<>(sessions).entrySet()) {
                SessionSubscription subscription = entry.getValue();
                if (!subscription.session().isOpen()) {
                    sessions.remove(entry.getKey());
                } else if (matchId.equals(subscription.matchId())) {
                    send(subscription.session(), response);
                }
            }
        }
    }

    private boolean send(WebSocketSession session, Object response) {
        if (!session.isOpen()) {
            sessions.remove(session.getId());
            return false;
        }
        try {
            session.sendMessage(new TextMessage(objectMapper.writeValueAsString(response)));
            return true;
        } catch (JsonProcessingException ex) {
            throw new IllegalStateException("Unable to serialize event", ex);
        } catch (IOException ex) {
            sessions.remove(session.getId());
            try {
                session.close(CloseStatus.SERVER_ERROR);
            } catch (IOException ignored) {
                // Session cleanup is best-effort.
            }
            return false;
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

    private static final class SessionSubscription {
        private final WebSocketSession session;
        private final String matchId;
        private int lastSequence;

        private SessionSubscription(WebSocketSession session, String matchId, int lastSequence) {
            this.session = session;
            this.matchId = matchId;
            this.lastSequence = lastSequence;
        }

        private WebSocketSession session() {
            return session;
        }

        private String matchId() {
            return matchId;
        }

        private int lastSequence() {
            return lastSequence;
        }

        private void setLastSequence(int lastSequence) {
            this.lastSequence = lastSequence;
        }
    }
}
