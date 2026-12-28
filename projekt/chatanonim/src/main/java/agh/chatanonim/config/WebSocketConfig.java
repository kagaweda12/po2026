package agh.chatanonim.config;

import agh.chatanonim.websocket.ChatHandshakeInterceptor;
import agh.chatanonim.websocket.ChatWebSocketHandler;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.socket.config.annotation.EnableWebSocket;
import org.springframework.web.socket.config.annotation.WebSocketConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketHandlerRegistry;
import org.springframework.context.annotation.Bean;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

// Konfiguracja polaczen WebSocket
@Configuration
@EnableWebSocket
public class WebSocketConfig implements WebSocketConfigurer {

    private final ChatWebSocketHandler chatWebSocketHandler;
    private final ChatHandshakeInterceptor handshakeInterceptor;

    public WebSocketConfig(
            ChatWebSocketHandler chatWebSocketHandler,
            ChatHandshakeInterceptor handshakeInterceptor) {

        this.chatWebSocketHandler = chatWebSocketHandler;
        this.handshakeInterceptor = handshakeInterceptor;
    }

    // Rejestracja i zabezpieczenie polaczen
    @Override
    public void registerWebSocketHandlers(
            WebSocketHandlerRegistry registry) {

        // Polaczenie anonimowego uczestnika
        registry.addHandler(
                chatWebSocketHandler,
                ChatHandshakeInterceptor.PARTICIPANT_PATH
        ).addInterceptors(handshakeInterceptor);

        // Polaczenie prowadzacego
        registry.addHandler(
                chatWebSocketHandler,
                ChatHandshakeInterceptor.HOST_PATH
        ).addInterceptors(handshakeInterceptor);
    }
    // Osobny watek do rozsylania zdarzen WebSocket
    @Bean(defaultCandidate = false)
    public ThreadPoolTaskExecutor chatWebSocketExecutor() {

        ThreadPoolTaskExecutor executor =
                new ThreadPoolTaskExecutor();

        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setQueueCapacity(500);
        executor.setThreadNamePrefix("chat-websocket-");

        return executor;
    }
}