package agh.chatanonim.websocket;

import agh.chatanonim.event.ChatEndedEvent;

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

class ChatEndedListenerTest {

    private ChatSessionRegistry sessionRegistry;
    private ChatEndedListener listener;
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

        listener = new ChatEndedListener(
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

    // 1. Powiadomienie i odlaczenie uzytkownikow spotkania
    @Test
    void shouldNotifyAndDisconnectMeetingUsers()
            throws Exception {

        WebSocketSession first =
                createSession(meetingId, false, 1001);

        WebSocketSession second =
                createSession(meetingId, false, 1002);

        WebSocketSession host =
                createSession(meetingId, true, null);

        // Uczestnik innego spotkania
        UUID otherMeetingId = UUID.randomUUID();

        WebSocketSession other =
                createSession(otherMeetingId, false, 1001);

        // Zakonczenie czatu
        listener.handleChatEnded(
                new ChatEndedEvent(meetingId)
        );

        // Sprawdzenie natychmiastowego usuniecia sesji
        assertTrue(
                sessionRegistry.getMeetingSessions(
                        meetingId
                ).isEmpty()
        );

        // Wykonanie zadania z kolejki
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
                "CHAT_ENDED",
                json.get("type").asString()
        );

        assertEquals(
                meetingId.toString(),
                json.get("meetingId").asString()
        );

        // Brak danych identyfikujacych uczestnikow
        assertFalse(json.has("anonymousId"));
        assertFalse(json.has("email"));
        assertFalse(json.has("token"));

        // Pozostali uzytkownicy otrzymuja to samo zdarzenie
        verify(second).sendMessage(message.getValue());
        verify(host).sendMessage(message.getValue());

        // Prawidlowe zamkniecie polaczen
        verify(first).close(CloseStatus.NORMAL);
        verify(second).close(CloseStatus.NORMAL);
        verify(host).close(CloseStatus.NORMAL);

        // Inne spotkanie pozostaje aktywne
        verify(other, never()).sendMessage(any());
        verify(other, never()).close(any());

        assertEquals(
                1,
                sessionRegistry.getMeetingSessions(
                        otherMeetingId
                ).size()
        );
    }

    // 2. Zakonczenie czatu przy przepelnieniu kolejki
    @Test
    void shouldCloseSessionsWhenExecutorRejectsTask()
            throws Exception {

        WebSocketSession participant =
                createSession(meetingId, false, 1001);

        WebSocketSession host =
                createSession(meetingId, true, null);

        // Symulacja przepelnienia kolejki
        doThrow(new TaskRejectedException(
                "Kolejka przepelniona"
        )).when(executor).execute(any(Runnable.class));

        listener.handleChatEnded(
                new ChatEndedEvent(meetingId)
        );

        // Polaczenia musza zostac zamkniete
        verify(participant).close(CloseStatus.NORMAL);
        verify(host).close(CloseStatus.NORMAL);

        assertTrue(
                sessionRegistry.getMeetingSessions(
                        meetingId
                ).isEmpty()
        );
    }
}