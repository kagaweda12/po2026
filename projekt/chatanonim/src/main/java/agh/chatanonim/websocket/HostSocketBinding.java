package agh.chatanonim.websocket;

import jakarta.servlet.http.HttpSessionBindingEvent;
import jakarta.servlet.http.HttpSessionBindingListener;

import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;

import java.util.List;

// Powiazanie polaczen WebSocket z sesja prowadzacego
public class HostSocketBinding implements HttpSessionBindingListener {

    public static final String ATTRIBUTE = "hostSocketBinding";

    private final ChatSessionRegistry sessionRegistry;
    private final ChatWebSocketSender sender;

    private boolean active = true;

    public HostSocketBinding(
            ChatSessionRegistry sessionRegistry,
            ChatWebSocketSender sender) {

        this.sessionRegistry = sessionRegistry;
        this.sender = sender;
    }

    // Rejestracja tylko podczas aktywnej sesji HTTP
    public synchronized boolean register(
            WebSocketSession session) {

        if (!active || !session.isOpen()) {
            return false;
        }

        sessionRegistry.register(session);

        return true;
    }

    // Sprawdzenie aktywnosci sesji
    public synchronized boolean isActive() {
        return active;
    }

    // Reakcja na wylogowanie lub wygasniecie sesji
    @Override
    public void valueUnbound(HttpSessionBindingEvent event) {

        List<WebSocketSession> sessions;

        synchronized (this) {

            active = false;

            sessions = sessionRegistry.getHostSessions(this);

            for (WebSocketSession session : sessions) {

                sessionRegistry.unregister(session);
            }
        }

        // Zamkniecie polaczen poza sekcja synchronizowana
        for (WebSocketSession session : sessions) {

            sender.close(
                    session,
                    CloseStatus.POLICY_VIOLATION
            );
        }
    }
}