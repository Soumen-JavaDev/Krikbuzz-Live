package com.krikbuzz.live.chat;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatRequest(
        @NotBlank(message = "Chat message is required")
        @Size(max = 500, message = "Chat message must not exceed 500 characters")
        String text
) {
}
