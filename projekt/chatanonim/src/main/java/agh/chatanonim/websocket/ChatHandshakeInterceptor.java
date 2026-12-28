package agh.chatanonim.websocket;

import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;

import agh.chatanonim.repository.MeetingRepository;

import agh.chatanonim.security.BearerTokenExtractor;
import agh.chatanonim.security.HostPrincipal;

import agh.chatanonim.service.AnonymousParticipantService;

import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;

import org.springframework.http.server.ServerHttpRequest;
import org.springframework.http.server.ServerHttpResponse;
import org.springframework.http.server.ServletServerHttpRequest;

import org.springframework.security.core.Authentication;
import org.springframework.security.web.servlet.util.matcher.PathPatternRequestMatcher;

import org.springframework.stereotype.Component;

import org.springframework.web.socket.WebSocketHandler;
import org.springframework.web.socket.server.HandshakeInterceptor;

import java.util.Map;
import java.util.UUID;

// Sprawdzenie uprawnien przed polaczeniem WebSocket
@Component
public class ChatHandshakeInterceptor implements HandshakeInterceptor {

    private final MeetingRepository meetingRepository;
    private final AnonymousParticipantService participantService;

    // Adresy polaczen WebSocket
    public static final String PARTICIPANT_PATH =
            "/ws/meetings/{meetingId}";

    public static final String HOST_PATH =
            "/ws/host/meetings/{meetingId}";

    private final PathPatternRequestMatcher participantMatcher =
            PathPatternRequestMatcher.withDefaults()
                    .matcher(HttpMethod.GET, PARTICIPANT_PATH);

    private final PathPatternRequestMatcher hostMatcher =
            PathPatternRequestMatcher.withDefaults()
                    .matcher(HttpMethod.GET, HOST_PATH);

    public ChatHandshakeInterceptor(
            MeetingRepository meetingRepository,
            AnonymousParticipantService participantService) {

        this.meetingRepository = meetingRepository;
        this.participantService = participantService;
    }

    // Weryfikacja przed otwarciem polaczenia
    @Override
    public boolean beforeHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler wsHandler,
            Map<String, Object> attributes) {

        if (!(request instanceof ServletServerHttpRequest servletRequest)) {
            return reject(response);
        }

        // Odrzucenie parametrow w adresie URL
        if (request.getURI().getRawQuery() != null) {
            return reject(response);
        }

        var httpRequest = servletRequest.getServletRequest();

        var hostMatch = hostMatcher.matcher(httpRequest);
        var participantMatch = participantMatcher.matcher(httpRequest);

        if (!hostMatch.isMatch() && !participantMatch.isMatch()) {
            return reject(response);
        }

        try {

            // Pobranie identyfikatora spotkania
            String id = hostMatch.isMatch()
                    ? hostMatch.getVariables().get("meetingId")
                    : participantMatch.getVariables().get("meetingId");

            UUID meetingId = UUID.fromString(id);

            // Sprawdzenie istnienia spotkania
            Meeting meeting = meetingRepository
                    .findById(meetingId)
                    .orElseThrow(() -> new SecurityException(
                            "Brak dostepu do spotkania"
                    ));

            // Polaczenie tylko podczas aktywnego czatu
            if (meeting.getStatus() != MeetingStatus.CHAT) {
                return reject(response);
            }

            if (hostMatch.isMatch()) {

                authenticateHost(request, meeting);

                // Pobranie istniejacej sesji HTTP
                var httpSession = httpRequest.getSession(false);

                if (httpSession == null) {
                    return reject(response);
                }

                // Sprawdzenie powiazania z sesja logowania
                Object value = httpSession.getAttribute(
                        HostSocketBinding.ATTRIBUTE
                );

                if (!(value instanceof HostSocketBinding binding)
                        || !binding.isActive()) {

                    return reject(response);
                }

                attributes.put("host", true);

                attributes.put(
                        HostSocketBinding.ATTRIBUTE,
                        binding
                );

            } else {

                int anonymousId = authenticateParticipant(
                        request, meetingId
                );

                attributes.put("host", false);
                attributes.put("anonymousId", anonymousId);
            }

            // Zapisanie identyfikatora spotkania
            attributes.put("meetingId", meetingId);

            return true;

        } catch (IllegalArgumentException
                 | SecurityException
                 | IllegalStateException exception) {

            return reject(response);
        }
    }

    // Uwierzytelnianie anonimowego uczestnika
    private int authenticateParticipant(
            ServerHttpRequest request,
            UUID meetingId) {

        String authorization = request.getHeaders()
                .getFirst(HttpHeaders.AUTHORIZATION);

        String token = BearerTokenExtractor.extract(authorization);

        return participantService.authenticateParticipant(
                meetingId, token
        );
    }

    // Sprawdzenie uprawnien prowadzacego
    private void authenticateHost(
            ServerHttpRequest request,
            Meeting meeting) {

        if (!(request.getPrincipal() instanceof Authentication authentication)
                || !authentication.isAuthenticated()
                || !(authentication.getPrincipal() instanceof HostPrincipal host)) {

            throw new SecurityException(
                    "Brak dostepu do spotkania"
            );
        }

        // Sprawdzenie wlasciciela spotkania
        if (!meeting.getHostId().equals(host.getHostId())) {

            throw new SecurityException(
                    "Brak uprawnien do spotkania"
            );
        }
    }

    // Odrzucenie niedozwolonego polaczenia
    private boolean reject(ServerHttpResponse response) {

        response.setStatusCode(HttpStatus.FORBIDDEN);

        return false;
    }

    // Dodatkowe operacje po nawiazaniu polaczenia
    @Override
    public void afterHandshake(
            ServerHttpRequest request,
            ServerHttpResponse response,
            WebSocketHandler wsHandler,
            Exception exception) {

        // Brak dodatkowych operacji
    }
}