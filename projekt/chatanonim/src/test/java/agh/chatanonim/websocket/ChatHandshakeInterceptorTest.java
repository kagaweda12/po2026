package agh.chatanonim.websocket;

import agh.chatanonim.model.HostAccount;
import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;

import agh.chatanonim.repository.MeetingRepository;

import agh.chatanonim.security.HostPrincipal;

import agh.chatanonim.service.AnonymousParticipantService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;

import org.springframework.http.server.ServletServerHttpRequest;
import org.springframework.http.server.ServletServerHttpResponse;

import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import org.springframework.web.socket.WebSocketHandler;

import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ChatHandshakeInterceptorTest {

    private MeetingRepository meetingRepository;
    private AnonymousParticipantService participantService;

    private ChatHandshakeInterceptor interceptor;

    private MockHttpServletRequest request;
    private MockHttpServletResponse response;

    private WebSocketHandler handler;

    private Map<String, Object> attributes;

    private UUID meetingId;
    private UUID hostId;

    private static final String TOKEN = "testowy_token";

    @BeforeEach
    void setUp() {

        // Symulacja repozytorium i serwisu
        meetingRepository = mock(MeetingRepository.class);

        participantService = mock(
                AnonymousParticipantService.class
        );

        interceptor = new ChatHandshakeInterceptor(
                meetingRepository,
                participantService
        );

        handler = mock(WebSocketHandler.class);

        meetingId = UUID.randomUUID();
        hostId = UUID.randomUUID();

        // Przygotowanie aktywnego spotkania
        prepareMeeting(MeetingStatus.CHAT);

        // Przygotowanie zadania uczestnika
        request = new MockHttpServletRequest(
                "GET",
                "/ws/meetings/" + meetingId
        );

        response = new MockHttpServletResponse();

        attributes = new HashMap<>();
    }

    // Przygotowanie spotkania o wybranym statusie
    private void prepareMeeting(MeetingStatus status) {

        Meeting meeting = new Meeting(
                meetingId,
                "Test WebSocket",
                hostId,
                status
        );

        when(meetingRepository.findById(meetingId))
                .thenReturn(Optional.of(meeting));
    }

    // Symulacja polaczenia prowadzacego
    private void prepareHost(UUID id) {

        HostPrincipal host = new HostPrincipal(
                new HostAccount(
                        id,
                        "test_host",
                        "test_hash",
                        true
                )
        );

        var authentication =
                new UsernamePasswordAuthenticationToken(
                        host,
                        null,
                        host.getAuthorities()
                );

        request = new MockHttpServletRequest(
                "GET",
                "/ws/host/meetings/" + meetingId
        );

        request.setUserPrincipal(authentication);
        // Symulacja aktywnej sesji HTTP prowadzacego
        HostSocketBinding binding = new HostSocketBinding(
                new ChatSessionRegistry(),
                mock(ChatWebSocketSender.class)
        );

        request.getSession().setAttribute(
                HostSocketBinding.ATTRIBUTE,
                binding
        );
    }

    // Proba nawiazania polaczenia
    private boolean connect() {

        return interceptor.beforeHandshake(
                new ServletServerHttpRequest(request),
                new ServletServerHttpResponse(response),
                handler,
                attributes
        );
    }

    // Sprawdzenie odrzucenia polaczenia
    private void assertRejected() {

        assertFalse(connect());

        assertEquals(
                HttpStatus.FORBIDDEN.value(),
                response.getStatus()
        );

        assertTrue(attributes.isEmpty());
    }

    // 1. Poprawne polaczenie anonimowego uczestnika
    @Test
    void shouldAcceptValidParticipant() {

        request.addHeader(
                HttpHeaders.AUTHORIZATION,
                "Bearer " + TOKEN
        );

        when(participantService.authenticateParticipant(
                meetingId, TOKEN
        )).thenReturn(1001);

        assertTrue(connect());

        // Sprawdzenie wszystkich zapisanych atrybutow
        assertEquals(
                Map.of(
                        "meetingId", meetingId,
                        "anonymousId", 1001,
                        "host", false
                ),
                attributes
        );
    }

    // 2. Brak tokenu uczestnika
    @Test
    void shouldRejectMissingToken() {

        assertRejected();

        verifyNoInteractions(participantService);
    }

    // 3. Niepoprawny token lub zablokowany uczestnik
    @Test
    void shouldRejectUnauthorizedParticipant() {

        request.addHeader(
                HttpHeaders.AUTHORIZATION,
                "Bearer " + TOKEN
        );

        when(participantService.authenticateParticipant(
                meetingId, TOKEN
        )).thenThrow(
                new SecurityException(
                        "Brak dostepu do spotkania"
                )
        );

        assertRejected();

        verify(participantService)
                .authenticateParticipant(meetingId, TOKEN);
    }

    // 4. Poprawne polaczenie wlasciciela spotkania
    @Test
    void shouldAcceptMeetingOwner() {

        prepareHost(hostId);

        assertTrue(connect());

        assertEquals(
                Map.of(
                        "meetingId", meetingId,
                        "host", true,
                        HostSocketBinding.ATTRIBUTE,
                        request.getSession().getAttribute(
                                HostSocketBinding.ATTRIBUTE
                        )
                ),
                attributes
        );
        verifyNoInteractions(participantService);
    }

    // 5. Proba polaczenia przez innego prowadzacego
    @Test
    void shouldRejectAnotherHost() {

        prepareHost(UUID.randomUUID());

        assertRejected();
    }

    // 6. Polaczenie po zakonczeniu czatu
    @Test
    void shouldRejectConnectionDuringSurvey() {

        prepareMeeting(MeetingStatus.SURVEY);

        request.addHeader(
                HttpHeaders.AUTHORIZATION,
                "Bearer " + TOKEN
        );

        assertRejected();

        verifyNoInteractions(participantService);
    }
}