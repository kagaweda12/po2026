package agh.chatanonim.websocket;

import agh.chatanonim.event.ParticipantBlockedEvent;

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

// Obsluga blokady uczestnika przez WebSocket
@Component
public class ParticipantBlockedListener {

    private final ChatSessionRegistry sessionRegistry;
    private final ChatWebSocketSender sender;
    private final ThreadPoolTaskExecutor executor;

    public ParticipantBlockedListener(
            ChatSessionRegistry sessionRegistry,
            ChatWebSocketSender sender,
            @Qualifier("chatWebSocketExecutor")
            ThreadPoolTaskExecutor executor) {

        this.sessionRegistry = sessionRegistry;
        this.sender = sender;
        this.executor = executor;
    }

    // Reakcja na zatwierdzenie blokady w bazie
    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT
    )
    public void handleParticipantBlocked(
            ParticipantBlockedEvent event) {

        // Pobranie wszystkich polaczen uczestnika
        List<WebSocketSession> sessions =
                sessionRegistry.getParticipantSessions(
                        event.meetingId(),
                        event.anonymousId()
                );

        if (sessions.isEmpty()) {
            return;
        }

        // Natychmiastowe usuniecie polaczen z rejestru
        for (WebSocketSession session : sessions) {

            sessionRegistry.unregister(session);
        }

        // Powiadomienie i zamkniecie polaczen
        try {

            executor.execute(() ->
                    notifyAndClose(event, sessions)
            );

        } catch (TaskRejectedException exception) {

            // Zamkniecie polaczen przy przepelnieniu kolejki
            closeSessions(sessions);
        }
    }

    // Wyslanie informacji o blokadzie
    private void notifyAndClose(
            ParticipantBlockedEvent event,
            List<WebSocketSession> sessions) {

        try {

            ChatWebSocketEvent blockedEvent =
                    ChatWebSocketEvent.participantBlocked(
                            event.meetingId()
                    );

            TextMessage message =
                    sender.createMessage(blockedEvent);

            for (WebSocketSession session : sessions) {

                sender.send(session, message);
            }

        } finally {

            // Zamkniecie nawet w przypadku bledu wysylki
            closeSessions(sessions);
        }
    }

    // Zamkniecie wszystkich polaczen uczestnika
    private void closeSessions(
            List<WebSocketSession> sessions) {

        for (WebSocketSession session : sessions) {

            sender.close(
                    session,
                    CloseStatus.POLICY_VIOLATION
            );
        }
    }
}