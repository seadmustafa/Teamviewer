package com.seadmustafa.teamviewer.signaling;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {
    private final SignalWebSocketHandler signalHandler;
    private final String[] allowedOrigins;

    public WebSocketConfig(
            SignalWebSocketHandler signalHandler,
            @Value("${app.allowed-origins}")
            String[] allowedOrigins) {
        this.signalHandler = signalHandler;
        this.allowedOrigins = allowedOrigins;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        registry.addHandler(signalHandler, "/signal")
                .addInterceptors(new RoomHandshakeInterceptor())
                .setAllowedOrigins(allowedOrigins);
    }
}
