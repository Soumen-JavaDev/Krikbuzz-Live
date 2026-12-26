package com.krikbuzz.live.websocket;

import com.krikbuzz.live.chat.ChatMessageResponse;

public record ChatMessageEvent(String type, String matchId, ChatMessageResponse message) {
}
