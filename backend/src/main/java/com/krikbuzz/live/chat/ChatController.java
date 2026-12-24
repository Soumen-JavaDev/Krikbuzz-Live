package com.krikbuzz.live.chat;

import com.krikbuzz.live.security.UserPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/matches")
public class ChatController {
    private final ChatService chatService;

    public ChatController(ChatService chatService) {
        this.chatService = chatService;
    }

    @PostMapping("/{id}/chat")
    public ChatMessageResponse send(
            @PathVariable String id,
            @Valid @RequestBody ChatRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        return chatService.send(id, request, principal);
    }
}
