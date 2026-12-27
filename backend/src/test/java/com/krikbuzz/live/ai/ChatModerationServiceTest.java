package com.krikbuzz.live.ai;

import com.krikbuzz.live.exception.ApiException;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ChatModerationServiceTest {

    private final GeminiClient geminiClient = mock(GeminiClient.class);
    private final ChatModerationService moderationService = new ChatModerationService(geminiClient);

    @Test
    void blocksKnownAbuseWithoutCallingGemini() {
        assertThat(moderationService.isAllowed("That was spam")).isFalse();
        verify(geminiClient, never()).generateText(org.mockito.ArgumentMatchers.anyString(), org.mockito.ArgumentMatchers.anyInt());
    }

    @Test
    void localFallbackDoesNotBlockWordsThatOnlyContainAKeywordAsASubstring() {
        assertThat(moderationService.isAllowed("Whatever happens, support the team!")).isTrue();
    }

    @Test
    void usesGeminiVerdictWhenConfigured() {
        when(geminiClient.isConfigured()).thenReturn(true);
        when(geminiClient.generateText(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.eq("What a great over!"),
                org.mockito.ArgumentMatchers.eq(16)
        )).thenReturn("APPROVED");

        assertThat(moderationService.isAllowed("What a great over!")).isTrue();
    }

    @Test
    void rejectsUnexpectedGeminiVerdicts() {
        when(geminiClient.isConfigured()).thenReturn(true);
        when(geminiClient.generateText(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.eq(16)
        )).thenReturn("probably okay");

        assertThatThrownBy(() -> moderationService.isAllowed("A match comment"))
                .isInstanceOf(ApiException.class)
                .hasMessage("AI moderation returned an invalid verdict");
    }

    @Test
    void fallsBackToLocalFilterWhenGeminiProviderFails() {
        when(geminiClient.isConfigured()).thenReturn(true);
        when(geminiClient.generateText(
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.eq(16)
        )).thenThrow(new ApiException(org.springframework.http.HttpStatus.BAD_GATEWAY, "AI provider request failed"));

        assertThat(moderationService.isAllowed("Great bowling spell!")).isTrue();
        assertThat(moderationService.isAllowed("you are an idiot spam")).isFalse();
    }
}
