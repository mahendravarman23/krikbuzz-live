package com.krikbuzz.live.websocket;

import com.krikbuzz.live.config.CorsProperties;
import com.krikbuzz.live.config.WebSocketProperties;
import jakarta.websocket.server.ServerContainer;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.web.servlet.ServletContextInitializer;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;

import java.util.List;

/**
 * Registers the native WebSocket endpoint at /ws with restricted browser origins.
 */
@Configuration
@EnableWebSocket
@EnableConfigurationProperties(WebSocketProperties.class)
public class WebSocketConfig implements WebSocketConfigurer {

    private final MatchWebSocketHandler handler;
    private final MatchHandshakeInterceptor handshakeInterceptor;
    private final CorsProperties corsProperties;
    private final WebSocketProperties webSocketProperties;

    public WebSocketConfig(
            MatchWebSocketHandler handler,
            MatchHandshakeInterceptor handshakeInterceptor,
            CorsProperties corsProperties,
            WebSocketProperties webSocketProperties
    ) {
        this.handler = handler;
        this.handshakeInterceptor = handshakeInterceptor;
        this.corsProperties = corsProperties;
        this.webSocketProperties = webSocketProperties;
    }

    @Override
    public void registerWebSocketHandlers(WebSocketHandlerRegistry registry) {
        List<String> origins = corsProperties.allowedOrigins() != null && !corsProperties.allowedOrigins().isEmpty()
                ? corsProperties.allowedOrigins()
                : List.of("http://localhost:5173");

        registry.addHandler(handler, "/ws")
                .addInterceptors(handshakeInterceptor)
                .setAllowedOrigins(origins.toArray(String[]::new));
    }

    @Bean
    public ServletContextInitializer webSocketContainerInitializer() {
        return servletContext -> {
            Object attr = servletContext.getAttribute("jakarta.websocket.server.ServerContainer");
            if (attr instanceof ServerContainer container) {
                container.setDefaultMaxTextMessageBufferSize(webSocketProperties.effectiveMaxBufferSize());
                container.setDefaultMaxBinaryMessageBufferSize(webSocketProperties.effectiveMaxBufferSize());
                container.setDefaultMaxSessionIdleTimeout(120_000L);
            }
        };
    }
}
