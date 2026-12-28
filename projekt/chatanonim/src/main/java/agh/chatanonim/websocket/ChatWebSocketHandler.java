package agh.chatanonim.websocket;

import org.springframework.stereotype.Component;

import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.TextWebSocketHandler;

import java.io.IOException;

// Obsluga polaczen WebSocket czatu
@Component
public class ChatWebSocketHandler extends TextWebSocketHandler {

    private final ChatSessionRegistry sessionRegistry;
    private final ChatSessionService sessionService;

    public ChatWebSocketHandler(
            ChatSessionRegistry sessionRegistry,
            ChatSessionService sessionService) {

        this.sessionRegistry = sessionRegistry;
        this.sessionService = sessionService;
    }

    // Obsluga nowego polaczenia
    @Override
    public void afterConnectionEstablished(
            WebSocketSession session) throws IOException {

        try {

            // Ponowna kontrola uprawnien przed rejestracja
            if (!sessionService.registerSession(session)) {

                session.close(CloseStatus.POLICY_VIOLATION);
            }

        } catch (RuntimeException exception) {

            // Usuniecie sesji w przypadku bledu transakcji
            sessionRegistry.unregister(session);

            if (session.isOpen()) {
                session.close(CloseStatus.SERVER_ERROR);
            }
        }
    }

    // Wysylanie wiadomosci odbywa sie przez REST API
    @Override
    protected void handleTextMessage(
            WebSocketSession session,
            TextMessage message) throws IOException {

        sessionRegistry.unregister(session);

        session.close(CloseStatus.POLICY_VIOLATION);
    }

    // Usuniecie zamknietego polaczenia
    @Override
    public void afterConnectionClosed(
            WebSocketSession session,
            CloseStatus status) {

        sessionRegistry.unregister(session);
    }

    // Obsluga bledu polaczenia
    @Override
    public void handleTransportError(
            WebSocketSession session,
            Throwable exception) throws IOException {

        sessionRegistry.unregister(session);

        if (session.isOpen()) {
            session.close(CloseStatus.SERVER_ERROR);
        }
    }
}