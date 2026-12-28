package agh.chatanonim.websocket;

import agh.chatanonim.event.ParticipantBlockedEvent;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.mockito.ArgumentCaptor;

import org.springframework.core.task.TaskRejectedException;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.TextMessage;
import org.springframework.web.socket.WebSocketSession;

import tools.jackson.databind.json.JsonMapper;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ParticipantBlockedListenerTest {

    private ChatSessionRegistry sessionRegistry;
    private ParticipantBlockedListener listener;
    private ThreadPoolTaskExecutor executor;

    private UUID meetingId;

    @BeforeEach
    void setUp() {

        sessionRegistry = new ChatSessionRegistry();

        ChatWebSocketSender sender =
                new ChatWebSocketSender(
                        JsonMapper.builder().build(),
                        sessionRegistry
                );

        executor = mock(ThreadPoolTaskExecutor.class);

        listener = new ParticipantBlockedListener(
                sessionRegistry,
                sender,
                executor
        );

        meetingId = UUID.randomUUID();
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

    // 1. Odlaczenie wszystkich sesji zablokowanego uczestnika
    @Test
    void shouldDisconnectOnlyBlockedParticipant()
            throws Exception {

        // Dwa polaczenia tego samego uczestnika
        WebSocketSession first =
                createSession(meetingId, false, 1001);

        WebSocketSession second =
                createSession(meetingId, false, 1001);

        // Pozostali uzytkownicy
        WebSocketSession active =
                createSession(meetingId, false, 1002);

        WebSocketSession host =
                createSession(meetingId, true, null);

        // Ten sam numer uczestnika w innym spotkaniu
        UUID otherMeetingId = UUID.randomUUID();

        WebSocketSession otherMeeting =
                createSession(otherMeetingId, false, 1001);

        // Zdarzenie blokady
        listener.handleParticipantBlocked(
                new ParticipantBlockedEvent(meetingId, 1001)
        );

        // Sesje musza zniknac przed wykonaniem zadania
        assertTrue(
                sessionRegistry.getParticipantSessions(
                        meetingId, 1001
                ).isEmpty()
        );

        assertEquals(
                2,
                sessionRegistry.getMeetingSessions(meetingId).size()
        );

        // Pobranie i wykonanie zadania z kolejki
        ArgumentCaptor<Runnable> task =
                ArgumentCaptor.forClass(Runnable.class);

        verify(executor).execute(task.capture());

        task.getValue().run();

        // Sprawdzenie tresci powiadomienia
        ArgumentCaptor<TextMessage> message =
                ArgumentCaptor.forClass(TextMessage.class);

        verify(first).sendMessage(message.capture());

        var json = JsonMapper.builder().build()
                .readTree(message.getValue().getPayload());

        assertEquals(
                "PARTICIPANT_BLOCKED",
                json.get("type").asString()
        );

        assertEquals(
                meetingId.toString(),
                json.get("meetingId").asString()
        );

        assertFalse(json.has("anonymousId"));
        assertFalse(json.has("token"));
        assertFalse(json.has("email"));

        // Drugie polaczenie rowniez otrzymuje powiadomienie
        verify(second).sendMessage(any(TextMessage.class));

        // Zamkniecie obu polaczen
        verify(first).close(CloseStatus.POLICY_VIOLATION);
        verify(second).close(CloseStatus.POLICY_VIOLATION);

        // Pozostale polaczenia pozostaja aktywne
        verify(active, never()).sendMessage(any());
        verify(host, never()).sendMessage(any());
        verify(otherMeeting, never()).sendMessage(any());

        verify(active, never()).close(any());
        verify(host, never()).close(any());
        verify(otherMeeting, never()).close(any());

        assertEquals(
                1,
                sessionRegistry.getMeetingSessions(
                        otherMeetingId
                ).size()
        );
    }

    // 2. Blokada przy niedostepnej kolejce WebSocket
    @Test
    void shouldDisconnectWhenExecutorRejectsTask()
            throws Exception {

        WebSocketSession blocked =
                createSession(meetingId, false, 1001);

        // Symulacja przepelnienia kolejki
        doThrow(new TaskRejectedException(
                "Kolejka przepelniona"
        )).when(executor).execute(any(Runnable.class));

        listener.handleParticipantBlocked(
                new ParticipantBlockedEvent(meetingId, 1001)
        );

        // Uczestnik musi zostac odlaczony
        verify(blocked).close(
                CloseStatus.POLICY_VIOLATION
        );

        assertTrue(
                sessionRegistry.getMeetingSessions(
                        meetingId
                ).isEmpty()
        );
    }
}