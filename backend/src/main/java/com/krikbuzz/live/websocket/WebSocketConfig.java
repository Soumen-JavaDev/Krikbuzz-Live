package com.krikbuzz.live.websocket;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final LiveBallHub liveBallHub;

    public WebSocketConfig(LiveBallHub liveBallHub) {
        this.liveBallHub = liveBallHub;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(liveBallHub, "/ws")
                .setAllowedOrigins("*");
    }
}
