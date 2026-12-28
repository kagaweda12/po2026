package agh.chatanonim.websocket;

import agh.chatanonim.event.ChatEndedEvent;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.stereotype.Component;

import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import java.util.List;

// Obsluga zakonczenia czatu przez WebSocket
@Component
public class ChatEndedListener {

    private final ChatSessionRegistry sessionRegistry;
    private final ChatWebSocketSender sender;
    private final ThreadPoolTaskExecutor executor;

    public ChatEndedListener(
            ChatSessionRegistry sessionRegistry,
            ChatWebSocketSender sender,
            @Qualifier("chatWebSocketExecutor")
            ThreadPoolTaskExecutor executor) {

        this.sessionRegistry = sessionRegistry;
        this.sender = sender;
        this.executor = executor;
    }

    // Reakcja na zatwierdzenie zakonczenia czatu
    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT
    )
    public void handleChatEnded(ChatEndedEvent event) {

        // Pobranie polaczen zakonczonego czatu
        List<WebSocketSession> sessions =
                sessionRegistry.getMeetingSessions(
                        event.meetingId()
                );

        if (sessions.isEmpty()) {
            return;
        }

        // Usuniecie polaczen z rejestru
        for (WebSocketSession session : sessions) {

            sessionRegistry.unregister(session);
        }

        // Powiadomienie wszystkich podlaczonych uzytkownikow
        try {

            executor.execute(() ->
                    notifyAndClose(event, sessions)
            );

        } catch (TaskRejectedException exception) {

            // Zamkniecie polaczen przy przepelnieniu kolejki
            closeSessions(sessions);
        }
    }

    // Wyslanie informacji o zakonczeniu czatu
    private void notifyAndClose(
            ChatEndedEvent event,
            List<WebSocketSession> sessions) {

        try {

            ChatWebSocketEvent endedEvent =
                    ChatWebSocketEvent.chatEnded(
                            event.meetingId()
                    );

            TextMessage message =
                    sender.createMessage(endedEvent);

            for (WebSocketSession session : sessions) {

                sender.send(session, message);
            }

        } finally {

            // Zamkniecie polaczen po wyslaniu informacji
            closeSessions(sessions);
        }
    }

    // Normalne zakonczenie polaczen WebSocket
    private void closeSessions(
            List<WebSocketSession> sessions) {

        for (WebSocketSession session : sessions) {

            sender.close(
                    session,
                    CloseStatus.NORMAL
            );
        }
    }
}