package com.krikbuzz.live.chat;

import com.krikbuzz.live.ai.ChatModerationService;
import com.krikbuzz.live.exception.ApiException;
import com.krikbuzz.live.match.MatchRepository;
import com.krikbuzz.live.security.UserPrincipal;
import com.krikbuzz.live.user.Role;
import com.krikbuzz.live.user.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ChatServiceTest {

    private final MatchRepository matchRepository = mock(MatchRepository.class);
    private final ChatMessageRepository chatRepository = mock(ChatMessageRepository.class);
    private final ChatModerationService moderationService = mock(ChatModerationService.class);
    private final UserRepository userRepository = mock(UserRepository.class);
    private final ApplicationEventPublisher eventPublisher = mock(ApplicationEventPublisher.class);
    private final ChatService chatService = new ChatService(
            matchRepository,
            chatRepository,
            moderationService,
            userRepository,
            eventPublisher
    );
    private final UserPrincipal principal = new UserPrincipal(
            UUID.randomUUID(), "Fan", "fan@example.com", "hash", Role.FAN
    );

    @Test
    void returns422ForModerationBlocks() {
        when(matchRepository.existsById("demo")).thenReturn(true);
        when(moderationService.isAllowed("abuse in chat")).thenReturn(false);

        assertThatThrownBy(() -> chatService.send("demo", new ChatRequest("abuse in chat"), principal))
                .isInstanceOf(ApiException.class)
                .satisfies(exception ->
                        org.assertj.core.api.Assertions.assertThat(((ApiException) exception).getStatus())
                                .isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY));
        verify(chatRepository, never()).save(any());
        verify(eventPublisher, never()).publishEvent(any(Object.class));
    }

    @Test
    void limitsEachFanToFiveMessagesPerTenSeconds() {
        when(matchRepository.existsById("demo")).thenReturn(true);
        when(moderationService.isAllowed(anyString())).thenReturn(true);
        when(chatRepository.save(any(ChatMessageEntity.class))).thenAnswer(invocation -> invocation.getArgument(0));

        for (int message = 0; message < 5; message++) {
            chatService.send("demo", new ChatRequest("message " + message), principal);
        }

        assertThatThrownBy(() -> chatService.send("demo", new ChatRequest("message six"), principal))
                .isInstanceOf(ApiException.class)
                .satisfies(exception ->
                        org.assertj.core.api.Assertions.assertThat(((ApiException) exception).getStatus())
                                .isEqualTo(HttpStatus.TOO_MANY_REQUESTS));
    }
}
