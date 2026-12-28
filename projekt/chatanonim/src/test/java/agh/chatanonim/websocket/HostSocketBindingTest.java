package agh.chatanonim.websocket;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.mock.web.MockHttpSession;

import org.springframework.web.socket.CloseStatus;
import org.springframework.web.socket.WebSocketSession;

import tools.jackson.databind.json.JsonMapper;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class HostSocketBindingTest {

    private ChatSessionRegistry sessionRegistry;
    private ChatWebSocketSender sender;

    private MockHttpSession httpSession;
    private HostSocketBinding binding;

    @BeforeEach
    void setUp() {

        sessionRegistry = new ChatSessionRegistry();

        sender = new ChatWebSocketSender(
                JsonMapper.builder().build(),
                sessionRegistry
        );

        // Przygotowanie sesji HTTP prowadzacego
        httpSession = new MockHttpSession();

        binding = new HostSocketBinding(
                sessionRegistry,
                sender
        );

        httpSession.setAttribute(
                HostSocketBinding.ATTRIBUTE,
                binding
        );
    }

    // Przygotowanie polaczenia prowadzacego
    private WebSocketSession createHostSession(
            UUID meetingId,
            HostSocketBinding hostBinding) {

        WebSocketSession session =
                mock(WebSocketSession.class);

        Map<String, Object> attributes = new HashMap<>();

        attributes.put("meetingId", meetingId);
        attributes.put("host", true);

        attributes.put(
                HostSocketBinding.ATTRIBUTE,
                hostBinding
        );

        when(session.getId())
                .thenReturn(UUID.randomUUID().toString());

        when(session.getAttributes())
                .thenReturn(attributes);

        when(session.isOpen()).thenReturn(true);

        return session;
    }

    // 1. Wylogowanie zamyka tylko powiazane polaczenia
    @Test
    void shouldCloseOnlyConnectionsOfInvalidatedSession()
            throws Exception {

        UUID firstMeeting = UUID.randomUUID();
        UUID secondMeeting = UUID.randomUUID();

        // Dwa spotkania otwarte w jednej sesji HTTP
        WebSocketSession first =
                createHostSession(firstMeeting, binding);

        WebSocketSession second =
                createHostSession(secondMeeting, binding);

        assertTrue(binding.register(first));
        assertTrue(binding.register(second));

        // Niezalezna sesja logowania
        HostSocketBinding otherBinding =
                new HostSocketBinding(
                        sessionRegistry,
                        sender
                );

        WebSocketSession other =
                createHostSession(firstMeeting, otherBinding);

        assertTrue(otherBinding.register(other));

        // Symulacja wylogowania prowadzacego
        httpSession.invalidate();

        // Sprawdzenie stanu sesji
        assertFalse(binding.isActive());
        assertTrue(otherBinding.isActive());

        // Zamkniecie powiazanych polaczen
        verify(first).close(CloseStatus.POLICY_VIOLATION);
        verify(second).close(CloseStatus.POLICY_VIOLATION);

        // Pozostala sesja nadal jest aktywna
        verify(other, never()).close(any());

        assertTrue(
                sessionRegistry.getHostSessions(binding)
                        .isEmpty()
        );

        assertEquals(
                1,
                sessionRegistry.getHostSessions(
                        otherBinding
                ).size()
        );
    }

    // 2. Brak mozliwosci polaczenia po wylogowaniu
    @Test
    void shouldRejectRegistrationAfterLogout() {

        UUID meetingId = UUID.randomUUID();

        // Polaczenie przygotowane przed wylogowaniem
        WebSocketSession session =
                createHostSession(meetingId, binding);

        // Uniewaznienie sesji przed rejestracja
        httpSession.invalidate();

        assertFalse(binding.isActive());

        // Proba rejestracji po wylogowaniu
        assertFalse(binding.register(session));

        assertTrue(
                sessionRegistry.getMeetingSessions(
                        meetingId
                ).isEmpty()
        );
    }
}