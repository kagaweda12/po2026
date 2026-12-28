package agh.chatanonim.websocket;

import agh.chatanonim.event.MessageCreatedEvent;

import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;
import agh.chatanonim.model.Message;

import agh.chatanonim.repository.AnonymousParticipantRepository;
import agh.chatanonim.repository.MeetingRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ChatMessageListenerTest {

    private ChatSessionRegistry sessionRegistry;
    private ChatMessageListener listener;

    private MeetingRepository meetingRepository;
    private AnonymousParticipantRepository participantRepository;

    private UUID meetingId;
    private UUID hostId;

    @BeforeEach
    void setUp() {

        sessionRegistry = new ChatSessionRegistry();

        meetingRepository = mock(MeetingRepository.class);

        participantRepository = mock(
                AnonymousParticipantRepository.class
        );

        ChatWebSocketSender sender =
                new ChatWebSocketSender(
                        JsonMapper.builder().build(),
                        sessionRegistry
                );

        // Natychmiastowe wykonanie zadania podczas testu
        ThreadPoolTaskExecutor executor =
                mock(ThreadPoolTaskExecutor.class);

        doAnswer(invocation -> {

            Runnable task = invocation.getArgument(0);

            task.run();

            return null;

        }).when(executor).execute(any(Runnable.class));

        listener = new ChatMessageListener(
                sessionRegistry,
                sender,
                meetingRepository,
                participantRepository,
                executor
        );

        meetingId = UUID.randomUUID();
        hostId = UUID.randomUUID();

        prepareMeeting(MeetingStatus.CHAT);

        // Aktywni uczestnicy spotkania
        when(participantRepository.findActiveParticipantIds(
                meetingId
        )).thenReturn(Set.of(1001, 1002));
    }

    // Przygotowanie spotkania
    private void prepareMeeting(MeetingStatus status) {

        Meeting meeting = new Meeting(
                meetingId,
                "Test rozsylania wiadomosci",
                hostId,
                status
        );

        when(meetingRepository.findById(meetingId))
                .thenReturn(Optional.of(meeting));
    }

    // Przygotowanie polaczenia WebSocket
    private WebSocketSession createSession(
            UUID id,
            boolean host,
            Integer anonymousId) {

        WebSocketSession session =
                mock(WebSocketSession.class);

        Map<String, Object> attributes = new HashMap<>();

        attributes.put("meetingId", id);
        attributes.put("host", host);

        if (anonymousId != null) {
            attributes.put("anonymousId", anonymousId);
        }

        when(session.getId())
                .thenReturn(UUID.randomUUID().toString());

        when(session.getAttributes())
                .thenReturn(attributes);

        when(session.isOpen()).thenReturn(true);

        sessionRegistry.register(session);

        return session;
    }

    // Symulacja zdarzenia nowej wiadomosci
    private void sendMessage() {

        Message message = new Message(
                meetingId,
                1001,
                null,
                "Testowa wiadomosc"
        );

        listener.handleMessageCreated(
                new MessageCreatedEvent(message)
        );
    }

    // 1. Wysylka do uczestnika i prowadzacego
    @Test
    void shouldSendMessageToParticipantAndHost()
            throws Exception {

        WebSocketSession participant =
                createSession(meetingId, false, 1001);

        WebSocketSession host =
                createSession(meetingId, true, null);

        sendMessage();

        verify(participant).sendMessage(
                any(TextMessage.class)
        );

        verify(host).sendMessage(
                any(TextMessage.class)
        );

        assertEquals(
                2,
                sessionRegistry.getMeetingSessions(meetingId).size()
        );

        // Jedno zapytanie o aktywnych uczestnikow
        verify(participantRepository, times(1))
                .findActiveParticipantIds(meetingId);
    }

    // 2. Izolacja polaczen roznych spotkan
    @Test
    void shouldNotSendMessageToAnotherMeeting()
            throws Exception {

        UUID otherMeetingId = UUID.randomUUID();

        WebSocketSession participant =
                createSession(meetingId, false, 1001);

        WebSocketSession otherParticipant =
                createSession(otherMeetingId, false, 1001);

        sendMessage();

        verify(participant).sendMessage(
                any(TextMessage.class)
        );

        verify(otherParticipant, never())
                .sendMessage(any());

        assertEquals(
                1,
                sessionRegistry.getMeetingSessions(meetingId).size()
        );

        assertEquals(
                1,
                sessionRegistry.getMeetingSessions(otherMeetingId).size()
        );
    }

    // 3. Zablokowany uczestnik nie otrzymuje wiadomosci
    @Test
    void shouldDisconnectBlockedParticipant()
            throws Exception {

        WebSocketSession blocked =
                createSession(meetingId, false, 1003);

        WebSocketSession active =
                createSession(meetingId, false, 1001);

        sendMessage();

        verify(blocked, never()).sendMessage(any());

        verify(blocked).close(
                CloseStatus.POLICY_VIOLATION
        );

        verify(active).sendMessage(
                any(TextMessage.class)
        );

        assertTrue(
                sessionRegistry.getParticipantSessions(
                        meetingId, 1003
                ).isEmpty()
        );
    }

    // 4. Brak wysylki po zakonczeniu czatu
    @Test
    void shouldNotSendMessageAfterChatEnds()
            throws Exception {

        WebSocketSession participant =
                createSession(meetingId, false, 1001);

        WebSocketSession host =
                createSession(meetingId, true, null);

        prepareMeeting(MeetingStatus.SURVEY);

        sendMessage();

        verify(participant, never()).sendMessage(any());

        verify(host, never()).sendMessage(any());

        verifyNoInteractions(participantRepository);
    }

    // 5. Awaria jednego polaczenia
    @Test
    void shouldContinueSendingAfterConnectionFailure()
            throws Exception {

        WebSocketSession brokenSession =
                createSession(meetingId, false, 1001);

        WebSocketSession workingSession =
                createSession(meetingId, false, 1002);

        doThrow(new IOException("Blad polaczenia"))
                .when(brokenSession)
                .sendMessage(any());

        sendMessage();

        verify(workingSession).sendMessage(
                any(TextMessage.class)
        );

        verify(brokenSession).close(
                CloseStatus.SERVER_ERROR
        );

        assertEquals(
                1,
                sessionRegistry.getMeetingSessions(meetingId).size()
        );
    }
    // 6. Brak wysylki do usunietego polaczenia
    @Test
    void shouldNotSendToUnregisteredSession()
            throws Exception {

        WebSocketSession participant =
                createSession(meetingId, false, 1001);

        // Pobranie sesji tak jak podczas rozsylania
        WebSocketSession registered =
                sessionRegistry.getMeetingSessions(meetingId)
                        .getFirst();

        // Usuniecie sesji po pobraniu listy odbiorcow
        sessionRegistry.unregister(participant);

        ChatWebSocketSender sender =
                new ChatWebSocketSender(
                        JsonMapper.builder().build(),
                        sessionRegistry
                );

        // Proba wyslania przez wczesniej pobrana sesje
        sender.sendIfRegistered(
                registered,
                new TextMessage("Test")
        );

        verify(participant, never()).sendMessage(any());

        assertFalse(
                sessionRegistry.isRegistered(registered)
        );
    }
}