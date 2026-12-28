package agh.chatanonim.websocket;

import org.springframework.stereotype.Component;

import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import tools.jackson.databind.ObjectMapper;

import java.io.IOException;

// Wysylanie zdarzen przez WebSocket
@Component
public class ChatWebSocketSender {

    private final ObjectMapper objectMapper;
    private final ChatSessionRegistry sessionRegistry;

    public ChatWebSocketSender(
            ObjectMapper objectMapper,
            ChatSessionRegistry sessionRegistry) {

        this.objectMapper = objectMapper;
        this.sessionRegistry = sessionRegistry;
    }

    // Zamiana zdarzenia na wiadomosc JSON
    public TextMessage createMessage(
            ChatWebSocketEvent event) {

        String json = objectMapper.writeValueAsString(event);

        return new TextMessage(json);
    }

    // Wyslanie wiadomosci do pojedynczego polaczenia
    public void send(
            WebSocketSession session,
            TextMessage message) {

        try {

            if (!session.isOpen()) {

                sessionRegistry.unregister(session);
                return;
            }

            session.sendMessage(message);

        } catch (IOException | RuntimeException exception) {

            // Usuniecie uszkodzonego polaczenia
            close(session, CloseStatus.SERVER_ERROR);
        }
    }

    // Wysylanie wiadomosci tylko do aktywnego polaczenia
    public void sendIfRegistered(
            WebSocketSession session,
            TextMessage message) {

        synchronized (session) {

            // Ponowne sprawdzenie przed wyslaniem
            if (!sessionRegistry.isRegistered(session)) {
                return;
            }

            send(session, message);
        }
    }

    // Bezpieczne zamkniecie polaczenia
    public void close(
            WebSocketSession session,
            CloseStatus status) {

        sessionRegistry.unregister(session);

        try {

            if (session.isOpen()) {
                session.close(status);
            }

        } catch (IOException | RuntimeException exception) {

            // Polaczenie zostalo juz usuniete z rejestru
        }
    }
}