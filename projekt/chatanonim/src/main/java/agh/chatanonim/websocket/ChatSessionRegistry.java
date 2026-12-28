package agh.chatanonim.websocket;

import org.springframework.stereotype.Component;

import org.springframework.web.socket.WebSocketSession;
import org.springframework.web.socket.handler.ConcurrentWebSocketSessionDecorator;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

// Rejestr aktywnych polaczen WebSocket
@Component
public class ChatSessionRegistry {

    // Limit czasu wysylania wiadomosci
    private static final int SEND_TIME_LIMIT = 5000;

    // Maksymalny rozmiar bufora wiadomosci
    private static final int BUFFER_SIZE_LIMIT = 65536;

    // Przechowywanie polaczen wedlug identyfikatora sesji
    private final Map<String, WebSocketSession> sessions =
            new ConcurrentHashMap<>();

    // Dodanie nowego polaczenia
    public void register(WebSocketSession session) {

        WebSocketSession safeSession =
                new ConcurrentWebSocketSessionDecorator(
                        session,
                        SEND_TIME_LIMIT,
                        BUFFER_SIZE_LIMIT
                );

        sessions.put(session.getId(), safeSession);
    }

    // Bezpieczne usuniecie polaczenia z rejestru
    public void unregister(WebSocketSession session) {

        WebSocketSession registered =
                sessions.get(session.getId());

        if (registered == null) {
            return;
        }

        synchronized (registered) {

            sessions.remove(
                    session.getId(),
                    registered
            );
        }
    }

    // Pobranie polaczen wybranego spotkania
    public List<WebSocketSession> getMeetingSessions(
            UUID meetingId) {

        return sessions.values()
                .stream()
                .filter(WebSocketSession::isOpen)
                .filter(session -> meetingId.equals(
                        session.getAttributes().get("meetingId")
                ))
                .toList();
    }

    // Pobranie polaczen konkretnego uczestnika
    public List<WebSocketSession> getParticipantSessions(
            UUID meetingId,
            int anonymousId) {

        return getMeetingSessions(meetingId)
                .stream()
                .filter(session -> Boolean.FALSE.equals(
                        session.getAttributes().get("host")
                ))
                .filter(session -> Integer.valueOf(anonymousId)
                        .equals(session.getAttributes()
                                .get("anonymousId")))
                .toList();
    }
    // Sprawdzenie czy polaczenie nadal jest zarejestrowane
    public boolean isRegistered(WebSocketSession session) {

        return sessions.get(session.getId()) == session
                && session.isOpen();
    }
    // Pobranie polaczen konkretnej sesji prowadzacego
    public List<WebSocketSession> getHostSessions(
            HostSocketBinding binding) {

        return sessions.values()
                .stream()
                .filter(session -> Boolean.TRUE.equals(
                        session.getAttributes().get("host")
                ))
                .filter(session ->
                        session.getAttributes().get(
                                HostSocketBinding.ATTRIBUTE
                        ) == binding
                )
                .toList();
    }
}