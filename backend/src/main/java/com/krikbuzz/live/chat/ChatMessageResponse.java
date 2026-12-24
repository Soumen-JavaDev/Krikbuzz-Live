package com.krikbuzz.live.chat;

import java.time.Instant;
import java.util.UUID;

public record ChatMessageResponse(
        UUID id,
        UUID userId,
        String userName,
        String text,
        Instant createdAt,
        String moderationStatus
) {
}
