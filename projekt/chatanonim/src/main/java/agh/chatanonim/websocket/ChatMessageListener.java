package agh.chatanonim.websocket;

import agh.chatanonim.event.MessageCreatedEvent;
import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;

import agh.chatanonim.repository.AnonymousParticipantRepository;
import agh.chatanonim.repository.MeetingRepository;

import agh.chatanonim.web.dto.response.MessageResponse;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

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
import java.util.Set;
import java.util.UUID;

// Rozsylanie nowych wiadomosci po zatwierdzeniu transakcji
@Component
public class ChatMessageListener {

    private static final Logger log =
            LoggerFactory.getLogger(ChatMessageListener.class);

    private final ChatSessionRegistry sessionRegistry;
    private final ChatWebSocketSender sender;
    private final MeetingRepository meetingRepository;
    private final AnonymousParticipantRepository participantRepository;
    private final ThreadPoolTaskExecutor executor;

    public ChatMessageListener(
            ChatSessionRegistry sessionRegistry,
            ChatWebSocketSender sender,
            MeetingRepository meetingRepository,
            AnonymousParticipantRepository participantRepository,
            @Qualifier("chatWebSocketExecutor")
            ThreadPoolTaskExecutor executor) {

        this.sessionRegistry = sessionRegistry;
        this.sender = sender;
        this.meetingRepository = meetingRepository;
        this.participantRepository = participantRepository;
        this.executor = executor;
    }

    // Reakcja na zatwierdzenie zapisu wiadomosci
    @TransactionalEventListener(
            phase = TransactionPhase.AFTER_COMMIT
    )
    public void handleMessageCreated(MessageCreatedEvent event) {

        MessageResponse message =
                MessageResponse.from(event.message());

        try {

            executor.execute(() -> {

                try {

                    broadcast(message);

                } catch (RuntimeException exception) {

                    // Nie zapisujemy tresci wiadomosci w logach
                    log.warn("Nie udalo sie rozeslac wiadomosci");
                }
            });

        } catch (TaskRejectedException exception) {

            log.warn("Kolejka WebSocket jest niedostepna");
        }
    }

    // Rozeslanie wiadomosci do uczestnikow spotkania
    private void broadcast(MessageResponse message) {

        UUID meetingId = message.meetingId();

        // Pobranie polaczen danego spotkania
        List<WebSocketSession> sessions =
                sessionRegistry.getMeetingSessions(meetingId);

        if (sessions.isEmpty()) {
            return;
        }

        // Ponowne sprawdzenie statusu spotkania
        Meeting meeting = meetingRepository
                .findById(meetingId)
                .orElse(null);

        if (meeting == null
                || meeting.getStatus() != MeetingStatus.CHAT) {

            return;
        }

        // Pobranie aktywnych uczestnikow jednym zapytaniem
        Set<Integer> activeIds =
                participantRepository.findActiveParticipantIds(
                        meetingId
                );

        // Przygotowanie wspolnej wiadomosci JSON
        ChatWebSocketEvent event =
                ChatWebSocketEvent.newMessage(message);

        TextMessage textMessage =
                sender.createMessage(event);
        // Wyslanie wiadomosci do uprawnionych odbiorcow
        for (WebSocketSession session : sessions) {

            // Pominiecie usunietego polaczenia
            if (!sessionRegistry.isRegistered(session)) {
                continue;
            }

            // Sprawdzenie uprawnien odbiorcy
            if (canReceiveMessage(session, activeIds)) {

                sender.sendIfRegistered(session, textMessage);

            } else {

                sender.close(
                        session,
                        CloseStatus.POLICY_VIOLATION
                );
            }
        }
    }

    // Sprawdzenie uprawnien odbiorcy
    private boolean canReceiveMessage(
            WebSocketSession session,
            Set<Integer> activeIds) {

        Object host = session.getAttributes().get("host");

        // Prowadzacy zweryfikowany podczas polaczenia
        if (Boolean.TRUE.equals(host)) {
            return true;
        }

        Object anonymousId =
                session.getAttributes().get("anonymousId");

        return Boolean.FALSE.equals(host)
                && anonymousId instanceof Integer id
                && activeIds.contains(id);
    }
}