package agh.chatanonim.websocket;

import agh.chatanonim.model.AnonymousParticipant;
import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;

import agh.chatanonim.repository.AnonymousParticipantRepository;
import agh.chatanonim.repository.MeetingRepository;

import agh.chatanonim.security.HostPrincipal;

import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import org.springframework.web.socket.WebSocketSession;

import java.util.Map;
import java.util.UUID;

// Bezpieczna rejestracja polaczen WebSocket
@Service
public class ChatSessionService {

    private final MeetingRepository meetingRepository;
    private final AnonymousParticipantRepository participantRepository;
    private final ChatSessionRegistry sessionRegistry;

    public ChatSessionService(
            MeetingRepository meetingRepository,
            AnonymousParticipantRepository participantRepository,
            ChatSessionRegistry sessionRegistry) {

        this.meetingRepository = meetingRepository;
        this.participantRepository = participantRepository;
        this.sessionRegistry = sessionRegistry;
    }

    // Ponowna kontrola uprawnien i rejestracja polaczenia
    @Transactional
    public boolean registerSession(WebSocketSession session) {

        Map<String, Object> attributes =
                session.getAttributes();

        // Sprawdzenie danych przekazanych przez interceptor
        if (!(attributes.get("meetingId") instanceof UUID meetingId)
                || !(attributes.get("host") instanceof Boolean host)) {

            return false;
        }

        // Blokada wspoldzielona do konca transakcji
        Meeting meeting = meetingRepository
                .findByIdForShare(meetingId)
                .orElse(null);

        if (meeting == null
                || meeting.getStatus() != MeetingStatus.CHAT) {

            return false;
        }

        if (host) {

            if (!isMeetingOwner(session, meeting)) {
                return false;
            }

            // Pobranie powiazania z sesja HTTP
            Object value = attributes.get(
                    HostSocketBinding.ATTRIBUTE
            );

            if (!(value instanceof HostSocketBinding binding)) {
                return false;
            }

            // Rejestracja z kontrola wylogowania
            return binding.register(session);

        } else {

            if (!isActiveParticipant(meetingId, attributes)) {
                return false;
            }
        }

        if (!session.isOpen()) {
            return false;
        }

        // Dodanie polaczenia przed zwolnieniem blokady
        sessionRegistry.register(session);

        return true;
    }

    // Sprawdzenie wlasciciela spotkania
    private boolean isMeetingOwner(
            WebSocketSession session,
            Meeting meeting) {

        if (!(session.getPrincipal()
                instanceof Authentication authentication)
                || !authentication.isAuthenticated()
                || !(authentication.getPrincipal()
                instanceof HostPrincipal host)) {

            return false;
        }

        return meeting.getHostId().equals(host.getHostId());
    }

    // Sprawdzenie aktualnego stanu uczestnika
    private boolean isActiveParticipant(
            UUID meetingId,
            Map<String, Object> attributes) {

        if (!(attributes.get("anonymousId")
                instanceof Integer anonymousId)
                || anonymousId <= 0) {

            return false;
        }

        AnonymousParticipant participant =
                participantRepository
                        .findByMeetingIdAndAnonymousId(
                                meetingId,
                                anonymousId
                        )
                        .orElse(null);

        return participant != null
                && !participant.isBlocked();
    }
}