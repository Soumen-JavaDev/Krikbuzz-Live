package com.krikbuzz.live.websocket;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.krikbuzz.live.chat.ChatMessageResponse;
import com.krikbuzz.live.ball.Ball;
import com.krikbuzz.live.ball.BallRepository;
import com.krikbuzz.live.ball.ExtraType;
import com.krikbuzz.live.scoreboard.BallResponse;
import org.junit.jupiter.api.Test;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.net.URI;
import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class LiveBallHubTest {

    private final BallRepository ballRepository = mock(BallRepository.class);
    private final ObjectMapper objectMapper = new ObjectMapper().findAndRegisterModules();
    private final LiveBallHub hub = new LiveBallHub(ballRepository, objectMapper);

    @Test
    void replaysInSequenceAndDoesNotDuplicateAReplayRaceWithLiveBroadcast() throws Exception {
        WebSocketSession session = mock(WebSocketSession.class);
        when(session.getId()).thenReturn("session-1");
        when(session.getUri()).thenReturn(URI.create("ws://localhost/ws?matchId=match-1&since=1"));
        when(session.isOpen()).thenReturn(true);
        Ball second = ball(2);
        Ball third = ball(3);
        when(ballRepository.findTopByMatchIdOrderBySeqDesc("match-1")).thenReturn(java.util.Optional.of(third));
        when(ballRepository.findByMatchIdAndSeqGreaterThanAndSeqLessThanEqualOrderBySeqAsc("match-1", 1, 3))
                .thenReturn(List.of(second, third));

        hub.afterConnectionEstablished(session);
        hub.onBallRecorded(new BallRecordedEvent("match-1", BallResponse.from(third)));
        hub.onBallRecorded(new BallRecordedEvent("match-1", BallResponse.from(ball(4))));

        var captor = org.mockito.ArgumentCaptor.forClass(TextMessage.class);
        verify(session, org.mockito.Mockito.times(3)).sendMessage(captor.capture());
        List<JsonNode> messages = captor.getAllValues().stream()
                .map(message -> {
                    try {
                        return objectMapper.readTree(message.getPayload());
                    } catch (Exception exception) {
                        throw new IllegalStateException(exception);
                    }
                })
                .toList();
        assertThat(messages).extracting(message -> message.path("seq").asInt()).containsExactly(2, 3, 4);
        assertThat(messages).allSatisfy(message -> assertThat(message.path("type").asText()).isEqualTo("ball"));
    }

    @Test
    void fansOutEveryBallToFiftyConnectedSessions() throws Exception {
        when(ballRepository.findTopByMatchIdOrderBySeqDesc("match-1")).thenReturn(java.util.Optional.empty());
        when(ballRepository.findByMatchIdAndSeqGreaterThanAndSeqLessThanEqualOrderBySeqAsc("match-1", 0, 0))
                .thenReturn(List.of());
        List<WebSocketSession> sessions = new ArrayList<>();
        for (int index = 0; index < 50; index++) {
            WebSocketSession session = mock(WebSocketSession.class);
            when(session.getId()).thenReturn("session-" + index);
            when(session.getUri()).thenReturn(URI.create("ws://localhost/ws?matchId=match-1&since=0"));
            when(session.isOpen()).thenReturn(true);
            sessions.add(session);
            hub.afterConnectionEstablished(session);
        }

        hub.onBallRecorded(new BallRecordedEvent("match-1", BallResponse.from(ball(1))));

        for (WebSocketSession session : sessions) {
            verify(session).sendMessage(org.mockito.ArgumentMatchers.any(TextMessage.class));
        }
    }

    @Test
    void resumesFromCurrentTailWhenClientSuppliesASequenceAheadOfTheStream() throws Exception {
        WebSocketSession session = mock(WebSocketSession.class);
        when(session.getId()).thenReturn("future-sequence");
        when(session.getUri()).thenReturn(URI.create("ws://localhost/ws?matchId=match-1&since=99"));
        when(session.isOpen()).thenReturn(true);
        when(ballRepository.findTopByMatchIdOrderBySeqDesc("match-1")).thenReturn(java.util.Optional.of(ball(3)));
        when(ballRepository.findByMatchIdAndSeqGreaterThanAndSeqLessThanEqualOrderBySeqAsc("match-1", 3, 3))
                .thenReturn(List.of());

        hub.afterConnectionEstablished(session);
        hub.onBallRecorded(new BallRecordedEvent("match-1", BallResponse.from(ball(4))));

        verify(session).sendMessage(org.mockito.ArgumentMatchers.any(TextMessage.class));
    }

    @Test
    void broadcastsChatMessagesAsTypedMatchEvents() throws Exception {
        WebSocketSession session = mock(WebSocketSession.class);
        when(session.getId()).thenReturn("chat-session");
        when(session.getUri()).thenReturn(URI.create("ws://localhost/ws?matchId=match-1&since=0"));
        when(session.isOpen()).thenReturn(true);
        when(ballRepository.findTopByMatchIdOrderBySeqDesc("match-1")).thenReturn(java.util.Optional.empty());
        when(ballRepository.findByMatchIdAndSeqGreaterThanAndSeqLessThanEqualOrderBySeqAsc("match-1", 0, 0))
                .thenReturn(List.of());
        hub.afterConnectionEstablished(session);

        hub.onChatMessage(new ChatMessageEvent(
                "chat",
                "match-1",
                new ChatMessageResponse(
                        java.util.UUID.randomUUID(),
                        java.util.UUID.randomUUID(),
                        "Fan",
                        "Great over!",
                        java.time.Instant.now(),
                        "APPROVED"
                )
        ));

        var captor = org.mockito.ArgumentCaptor.forClass(TextMessage.class);
        verify(session).sendMessage(captor.capture());
        JsonNode message = objectMapper.readTree(captor.getValue().getPayload());
        assertThat(message.path("type").asText()).isEqualTo("chat");
        assertThat(message.path("message").path("text").asText()).isEqualTo("Great over!");
    }

    private Ball ball(int seq) {
        return new Ball("match-1", seq, 1, 1, seq, 1, 0, ExtraType.NONE, false, null);
    }
}
