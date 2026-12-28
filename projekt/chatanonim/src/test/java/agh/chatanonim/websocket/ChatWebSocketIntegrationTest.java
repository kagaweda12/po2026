package agh.chatanonim.websocket;

import agh.chatanonim.model.AnonymousParticipant;
import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;

import agh.chatanonim.repository.AnonymousParticipantRepository;
import agh.chatanonim.repository.MeetingRepository;
import agh.chatanonim.service.AnonymousParticipantService;
import agh.chatanonim.service.MeetingService;
import agh.chatanonim.service.ChatService;
import agh.chatanonim.model.HostAccount;
import agh.chatanonim.repository.HostAccountRepository;
import agh.chatanonim.web.dto.response.CsrfTokenResponse;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.net.CookieManager;
import java.net.CookiePolicy;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Optional;

import static org.mockito.Mockito.when;

import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;


import agh.chatanonim.service.TokenService;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.WebSocket;
import java.net.http.WebSocketHandshakeException;

import java.time.Duration;
import java.util.UUID;

import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionStage;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "server.address=127.0.0.1"
)
@ActiveProfiles("test")
class ChatWebSocketIntegrationTest {

    @Value("${local.server.port}")
    private int port;

    @Autowired
    private MeetingRepository meetingRepository;

    @Autowired
    private AnonymousParticipantRepository participantRepository;

    @Autowired
    private TokenService tokenService;

    @Autowired
    private ChatSessionRegistry sessionRegistry;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private AnonymousParticipantService participantService;

    @Autowired
    private MeetingService meetingService;

    @Autowired
    private ChatService chatService;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    @Qualifier("chatWebSocketExecutor")
    private ThreadPoolTaskExecutor executor;

    private HttpClient client;
    private WebSocket socket;

    private UUID meetingId;
    private UUID hostId;
    private String token;

    private boolean meetingSaved;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private HostAccountRepository hostAccountRepository;

    private HttpClient hostClient;
    private CookieManager cookieManager;

    // Fikcyjne dane logowania do testow
    private static final String HOST_USERNAME = "mock_host";
    private static final String HOST_PASSWORD = "TestPassword123!";

    @BeforeEach
    void setUp() {

        // Sprawdzenie czy korzystamy z bazy testowej
        String database = jdbcTemplate.queryForObject(
                "SELECT current_database()",
                String.class
        );

        assertEquals("chatanonim_test", database);

        // Przygotowanie klienta HTTP
        client = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();

        // Przygotowanie spotkania
        meetingId = UUID.randomUUID();
        hostId = UUID.randomUUID();

        Meeting meeting = new Meeting(
                meetingId,
                "TEST_ROLLBACK_WS_" + UUID.randomUUID(),
                hostId,
                MeetingStatus.CHAT
        );

        meetingRepository.save(meeting);
        meetingSaved = true;

        // Przygotowanie anonimowego uczestnika
        token = tokenService.generateToken();

        participantRepository.save(
                new AnonymousParticipant(
                        meetingId,
                        1001,
                        tokenService.hashToken(token)
                )
        );
    }

    @AfterEach
    void cleanUp() {

        try {

            // Zamkniecie polaczenia WebSocket
            if (socket != null) {
                socket.abort();
            }

            if (client != null) {
                client.shutdownNow();
            }
            if (hostClient != null) {
                hostClient.shutdownNow();
            }

        } finally {

            // Usuniecie danych utworzonych przez test
            if (meetingSaved) {

                jdbcTemplate.queryForObject(
                        "SELECT test_support.cleanup_rollback_test(?)",
                        Object.class,
                        meetingId
                );
            }
        }
    }

    // Adres polaczenia WebSocket
    private URI getWebSocketUri() {

        return URI.create(
                "ws://127.0.0.1:" + port
                        + "/ws/meetings/" + meetingId
        );
    }

    // Nawiazanie polaczenia z tokenem uczestnika
    private WebSocket connect(
            String participantToken,
            TestWebSocketListener listener) throws Exception {

        return client.newWebSocketBuilder()
                .header(
                        "Authorization",
                        "Bearer " + participantToken
                )
                .connectTimeout(Duration.ofSeconds(5))
                .buildAsync(getWebSocketUri(), listener)
                .get(10, TimeUnit.SECONDS);
    }

    // Oczekiwanie na rejestracje polaczenia przez serwer
    private void waitForRegistration() throws InterruptedException {

        long deadline = System.nanoTime()
                + TimeUnit.SECONDS.toNanos(5);

        while (System.nanoTime() < deadline) {

            if (!sessionRegistry.getParticipantSessions(
                    meetingId, 1001
            ).isEmpty()) {

                return;
            }

            Thread.sleep(25);
        }

        fail("Serwer nie zarejestrowal polaczenia WebSocket");
    }

    // Wyslanie pytania przez REST API
    private HttpResponse<String> sendQuestion()
            throws Exception {

        URI uri = URI.create(
                "http://127.0.0.1:" + port
                        + "/api/meetings/" + meetingId
                        + "/messages"
        );

        HttpRequest request = HttpRequest.newBuilder()
                .uri(uri)
                .timeout(Duration.ofSeconds(10))
                .header("Content-Type", "application/json")
                .header("Authorization", "Bearer " + token)
                .POST(HttpRequest.BodyPublishers.ofString("""
                        {
                            "text": "Test komunikacji WebSocket"
                        }
                        """))
                .build();

        return client.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );
    }

    // Przygotowanie testowego konta prowadzacego
    private void prepareHostAccount(UUID accountId) {

        HostAccount account = new HostAccount(
                accountId,
                HOST_USERNAME,
                passwordEncoder.encode(HOST_PASSWORD),
                true
        );

        when(hostAccountRepository.findByUsername(HOST_USERNAME))
                .thenReturn(Optional.of(account));

        // Osobny klient przechowujacy ciasteczka sesji
        cookieManager = new CookieManager(
                null,
                CookiePolicy.ACCEPT_ALL
        );

        hostClient = HttpClient.newBuilder()
                .cookieHandler(cookieManager)
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    // Adres endpointu REST API
    private URI getHttpUri(String path) {

        return URI.create(
                "http://127.0.0.1:" + port + path
        );
    }

    // Pobranie rzeczywistego tokenu CSRF
    private CsrfTokenResponse getHostCsrf() throws Exception {

        HttpRequest request = HttpRequest.newBuilder()
                .uri(getHttpUri("/api/auth/csrf"))
                .timeout(Duration.ofSeconds(10))
                .GET()
                .build();

        HttpResponse<String> response = hostClient.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );

        assertEquals(200, response.statusCode());

        CsrfTokenResponse csrf = objectMapper.readValue(
                response.body(),
                CsrfTokenResponse.class
        );

        assertNotNull(csrf.headerName());
        assertNotNull(csrf.token());

        return csrf;
    }

    // Logowanie prowadzacego przez REST API
    private void loginHost() throws Exception {

        CsrfTokenResponse csrf = getHostCsrf();

        String form = "username="
                + URLEncoder.encode(
                HOST_USERNAME,
                StandardCharsets.UTF_8
        )
                + "&password="
                + URLEncoder.encode(
                HOST_PASSWORD,
                StandardCharsets.UTF_8
        );

        HttpRequest request = HttpRequest.newBuilder()
                .uri(getHttpUri("/api/auth/login"))
                .timeout(Duration.ofSeconds(10))
                .header(
                        "Content-Type",
                        "application/x-www-form-urlencoded"
                )
                .header(csrf.headerName(), csrf.token())
                .POST(HttpRequest.BodyPublishers.ofString(form))
                .build();

        HttpResponse<String> response = hostClient.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );

        assertEquals(204, response.statusCode());
    }

    // Pobranie identyfikatora zalogowanej sesji
    private String getSessionCookie() {

        return cookieManager.getCookieStore()
                .getCookies()
                .stream()
                .filter(cookie ->
                        cookie.getName().equals("JSESSIONID")
                                && !cookie.hasExpired()
                )
                .findFirst()
                .map(cookie ->
                        cookie.getName() + "=" + cookie.getValue()
                )
                .orElseThrow(() -> new IllegalStateException(
                        "Brak ciasteczka sesji prowadzacego"
                ));
    }

    // Polaczenie WebSocket uwierzytelnionego prowadzacego
    private WebSocket connectHost(
            TestWebSocketListener listener) throws Exception {

        URI uri = URI.create(
                "ws://127.0.0.1:" + port
                        + "/ws/host/meetings/" + meetingId
        );

        return client.newWebSocketBuilder()
                .header("Cookie", getSessionCookie())
                .connectTimeout(Duration.ofSeconds(5))
                .buildAsync(uri, listener)
                .get(10, TimeUnit.SECONDS);
    }

    // Oczekiwanie na rejestracje prowadzacego
    private void waitForHostRegistration()
            throws InterruptedException {

        long deadline = System.nanoTime()
                + TimeUnit.SECONDS.toNanos(5);

        while (System.nanoTime() < deadline) {

            boolean registered = sessionRegistry
                    .getMeetingSessions(meetingId)
                    .stream()
                    .anyMatch(session ->
                            Boolean.TRUE.equals(
                                    session.getAttributes().get("host")
                            )
                    );

            if (registered) {
                return;
            }

            Thread.sleep(25);
        }

        fail("Serwer nie zarejestrowal prowadzacego");
    }

    // Wylogowanie prowadzacego przez REST API
    private void logoutHost() throws Exception {

        // Pobranie aktualnego tokenu po zalogowaniu
        CsrfTokenResponse csrf = getHostCsrf();

        HttpRequest request = HttpRequest.newBuilder()
                .uri(getHttpUri("/api/auth/logout"))
                .timeout(Duration.ofSeconds(10))
                .header(csrf.headerName(), csrf.token())
                .POST(HttpRequest.BodyPublishers.noBody())
                .build();

        HttpResponse<String> response = hostClient.send(
                request,
                HttpResponse.BodyHandlers.ofString()
        );

        assertEquals(204, response.statusCode());
    }

    // 1. Rzeczywista komunikacja REST i WebSocket
    @Test
    void shouldReceiveSavedMessageThroughWebSocket()
            throws Exception {

        TestWebSocketListener listener =
                new TestWebSocketListener();

        // Polaczenie z serwerem
        socket = connect(token, listener);

        waitForRegistration();

        assertFalse(socket.isInputClosed());

        // Wyslanie pytania przez REST API
        HttpResponse<String> response = sendQuestion();

        assertTrue(
                response.statusCode() == 200
                        || response.statusCode() == 201,
                "Kod odpowiedzi REST: " + response.statusCode()
        );

        // Oczekiwanie na wiadomosc WebSocket
        String received = listener.messages.poll(
                10, TimeUnit.SECONDS
        );

        assertNotNull(
                received,
                "Nie otrzymano wiadomosci WebSocket"
        );

        // Odczyt odpowiedzi JSON
        var event = objectMapper.readTree(received);
        var message = event.get("message");
        var restMessage = objectMapper.readTree(response.body());

        assertEquals(
                "NEW_MESSAGE",
                event.get("type").asString()
        );

        assertEquals(
                meetingId.toString(),
                event.get("meetingId").asString()
        );

        assertNotNull(message);

        assertEquals(
                "Test komunikacji WebSocket",
                message.get("text").asString()
        );

        assertEquals(
                1001,
                message.get("authorId").asInt()
        );

        assertEquals(
                "QUESTION",
                message.get("type").asString()
        );

        // REST i WebSocket zwracaja te sama wiadomosc
        assertEquals(restMessage, message);

        // Sprawdzenie anonimowosci
        assertFalse(received.contains(token));
        assertFalse(received.contains("tokenHash"));
        assertFalse(received.contains("email"));
        assertFalse(received.contains("hostId"));
    }

    // 2. Odrzucenie nieprawidlowego tokenu
    @Test
    void shouldRejectInvalidWebSocketToken() {

        // Poprawny format, ale token nie istnieje w bazie
        String invalidToken = tokenService.generateToken();

        TestWebSocketListener listener =
                new TestWebSocketListener();

        ExecutionException exception = assertThrows(
                ExecutionException.class,
                () -> socket = connect(invalidToken, listener)
        );

        WebSocketHandshakeException handshakeException =
                assertInstanceOf(
                        WebSocketHandshakeException.class,
                        exception.getCause()
                );

        assertEquals(
                403,
                handshakeException.getResponse().statusCode()
        );

        assertTrue(
                sessionRegistry.getMeetingSessions(
                        meetingId
                ).isEmpty()
        );
    }

    // 3. Odlaczenie uczestnika po zablokowaniu
    @Test
    void shouldDisconnectBlockedParticipant()
            throws Exception {

        TestWebSocketListener listener =
                new TestWebSocketListener();

        socket = connect(token, listener);

        waitForRegistration();

        // Reczna blokada przez prowadzacego
        participantService.blockParticipant(
                meetingId,
                1001,
                hostId
        );

        // Oczekiwanie na powiadomienie o blokadzie
        String received = listener.messages.poll(
                10, TimeUnit.SECONDS
        );

        assertNotNull(
                received,
                "Brak powiadomienia o blokadzie"
        );

        var event = objectMapper.readTree(received);

        assertEquals(
                "PARTICIPANT_BLOCKED",
                event.get("type").asString()
        );

        assertEquals(
                meetingId.toString(),
                event.get("meetingId").asString()
        );

        // Sprawdzenie kodu zamkniecia polaczenia
        int closeCode = listener.closeCode.get(
                10, TimeUnit.SECONDS
        );

        assertEquals(1008, closeCode);

        // Sprawdzenie usuniecia sesji z rejestru
        assertTrue(
                sessionRegistry.getParticipantSessions(
                        meetingId, 1001
                ).isEmpty()
        );

        // Zablokowany uczestnik nie moze polaczyc sie ponownie
        ExecutionException exception = assertThrows(
                ExecutionException.class,
                () -> socket = connect(
                        token,
                        new TestWebSocketListener()
                )
        );

        WebSocketHandshakeException handshakeException =
                assertInstanceOf(
                        WebSocketHandshakeException.class,
                        exception.getCause()
                );

        assertEquals(
                403,
                handshakeException.getResponse().statusCode()
        );
    }

    // 4. Zakonczenie czatu i przejscie do ankiety
    @Test
    void shouldNotifyParticipantWhenChatEnds()
            throws Exception {

        TestWebSocketListener listener =
                new TestWebSocketListener();

        socket = connect(token, listener);

        waitForRegistration();

        // Zakonczenie czatu przez prowadzacego
        meetingService.endChat(meetingId, hostId);

        // Oczekiwanie na informacje o zakonczeniu czatu
        String received = listener.messages.poll(
                10, TimeUnit.SECONDS
        );

        assertNotNull(
                received,
                "Brak informacji o zakonczeniu czatu"
        );

        var event = objectMapper.readTree(received);

        assertEquals(
                "CHAT_ENDED",
                event.get("type").asString()
        );

        assertEquals(
                meetingId.toString(),
                event.get("meetingId").asString()
        );

        // Normalne zamkniecie polaczenia
        int closeCode = listener.closeCode.get(
                10, TimeUnit.SECONDS
        );

        assertEquals(1000, closeCode);

        // Sprawdzenie statusu spotkania w bazie
        assertEquals(
                MeetingStatus.SURVEY,
                meetingRepository.findById(meetingId)
                        .orElseThrow()
                        .getStatus()
        );

        // Sprawdzenie usuniecia polaczen
        assertTrue(
                sessionRegistry.getMeetingSessions(
                        meetingId
                ).isEmpty()
        );

        // Po zakonczeniu czatu nie mozna polaczyc sie ponownie
        ExecutionException exception = assertThrows(
                ExecutionException.class,
                () -> socket = connect(
                        token,
                        new TestWebSocketListener()
                )
        );

        WebSocketHandshakeException handshakeException =
                assertInstanceOf(
                        WebSocketHandshakeException.class,
                        exception.getCause()
                );

        assertEquals(
                403,
                handshakeException.getResponse().statusCode()
        );
    }

    // 5. Brak wysylki po wycofaniu transakcji
    @Test
    void shouldNotBroadcastRolledBackMessage()
            throws Exception {

        TestWebSocketListener listener =
                new TestWebSocketListener();

        socket = connect(token, listener);

        waitForRegistration();

        TransactionTemplate transaction =
                new TransactionTemplate(transactionManager);

        // Zapis wiadomosci i wymuszenie rollbacku
        transaction.executeWithoutResult(status -> {

            chatService.sendQuestion(
                    meetingId,
                    token,
                    "Wiadomosc do wycofania"
            );

            status.setRollbackOnly();
        });

        // Sprawdzenie braku wiadomosci w bazie
        assertTrue(
                chatService.getMessagesForParticipant(
                        meetingId,
                        token
                ).isEmpty()
        );

        // Oczekiwanie na wykonanie poprzednich zadan kolejki
        executor.submit(() -> {
        }).get(10, TimeUnit.SECONDS);

        // Wyslanie poprawnej wiadomosci kontrolnej
        HttpResponse<String> response = sendQuestion();

        assertTrue(
                response.statusCode() == 200
                        || response.statusCode() == 201
        );

        // Pierwsza odebrana wiadomosc musi byc kontrolna
        String received = listener.messages.poll(
                10, TimeUnit.SECONDS
        );

        assertNotNull(received);

        var event = objectMapper.readTree(received);

        assertEquals(
                "Test komunikacji WebSocket",
                event.get("message").get("text").asString()
        );

        assertFalse(
                received.contains("Wiadomosc do wycofania")
        );

        // W bazie powinna pozostac jedna wiadomosc
        assertEquals(
                1,
                chatService.getMessagesForParticipant(
                        meetingId,
                        token
                ).size()
        );
    }

    // 6. Logowanie, odbior pytania i wylogowanie prowadzacego
    @Test
    void shouldReceiveMessageAndDisconnectHostAfterLogout()
            throws Exception {

        // Przygotowanie wlasciciela spotkania
        prepareHostAccount(hostId);

        loginHost();

        TestWebSocketListener listener =
                new TestWebSocketListener();

        // Polaczenie prowadzacego
        socket = connectHost(listener);

        waitForHostRegistration();

        assertFalse(socket.isInputClosed());

        // Anonimowy uczestnik wysyla pytanie
        HttpResponse<String> response = sendQuestion();

        assertTrue(
                response.statusCode() == 200
                        || response.statusCode() == 201
        );

        // Prowadzacy odbiera pytanie
        String received = listener.messages.poll(
                10, TimeUnit.SECONDS
        );

        assertNotNull(
                received,
                "Prowadzacy nie otrzymal pytania"
        );

        var event = objectMapper.readTree(received);

        assertEquals(
                "NEW_MESSAGE",
                event.get("type").asString()
        );

        assertEquals(
                meetingId.toString(),
                event.get("meetingId").asString()
        );

        var message = event.get("message");

        assertEquals(
                "Test komunikacji WebSocket",
                message.get("text").asString()
        );

        assertEquals(
                1001,
                message.get("authorId").asInt()
        );

        assertEquals(
                "QUESTION",
                message.get("type").asString()
        );

        // Kontrola anonimowosci uczestnika
        assertFalse(received.contains(token));
        assertFalse(received.contains("tokenHash"));
        assertFalse(received.contains("email"));

        // Wylogowanie prowadzacego
        logoutHost();

        // Automatyczne zamkniecie WebSocket
        int closeCode = listener.closeCode.get(
                10, TimeUnit.SECONDS
        );

        assertEquals(1008, closeCode);

        // Sprawdzenie usuniecia sesji z rejestru
        assertTrue(
                sessionRegistry.getMeetingSessions(
                        meetingId
                ).isEmpty()
        );
    }

    // 7. Brak dostepu prowadzacego do cudzego spotkania
    @Test
    void shouldRejectHostFromAnotherMeeting()
            throws Exception {

        // Konto nie jest wlascicielem spotkania
        prepareHostAccount(UUID.randomUUID());

        loginHost();

        TestWebSocketListener listener =
                new TestWebSocketListener();

        ExecutionException exception = assertThrows(
                ExecutionException.class,
                () -> socket = connectHost(listener)
        );

        WebSocketHandshakeException handshakeException =
                assertInstanceOf(
                        WebSocketHandshakeException.class,
                        exception.getCause()
                );

        // Serwer odrzuca dostep do cudzego spotkania
        assertEquals(
                403,
                handshakeException.getResponse().statusCode()
        );

        // Brak nieuprawnionego polaczenia
        assertTrue(
                sessionRegistry.getMeetingSessions(
                        meetingId
                ).isEmpty()
        );

        logoutHost();
    }

    // 8. Izolacja dwoch jednoczesnie dzialajacych spotkan
    @Test
    void shouldIsolateMessagesBetweenMeetings()
            throws Exception {

        UUID otherMeetingId = UUID.randomUUID();
        UUID otherHostId = UUID.randomUUID();

        String otherToken = tokenService.generateToken();

        WebSocket otherSocket = null;
        boolean otherMeetingSaved = false;

        try {

            // Przygotowanie drugiego spotkania
            Meeting otherMeeting = new Meeting(
                    otherMeetingId,
                    "TEST_ROLLBACK_WS_" + UUID.randomUUID(),
                    otherHostId,
                    MeetingStatus.CHAT
            );

            meetingRepository.save(otherMeeting);
            otherMeetingSaved = true;

            // Uczestnik o takim samym anonimowym ID
            participantRepository.save(
                    new AnonymousParticipant(
                            otherMeetingId,
                            1001,
                            tokenService.hashToken(otherToken)
                    )
            );

            TestWebSocketListener firstListener =
                    new TestWebSocketListener();

            TestWebSocketListener secondListener =
                    new TestWebSocketListener();

            // Polaczenie z pierwszym spotkaniem
            socket = connect(token, firstListener);

            waitForRegistration();

            // Polaczenie z drugim spotkaniem
            URI otherUri = URI.create(
                    "ws://127.0.0.1:" + port
                            + "/ws/meetings/" + otherMeetingId
            );

            otherSocket = client.newWebSocketBuilder()
                    .header("Authorization", "Bearer " + otherToken)
                    .connectTimeout(Duration.ofSeconds(5))
                    .buildAsync(otherUri, secondListener)
                    .get(10, TimeUnit.SECONDS);

            // Oczekiwanie na rejestracje drugiego uczestnika
            long deadline = System.nanoTime()
                    + TimeUnit.SECONDS.toNanos(5);

            while (sessionRegistry.getParticipantSessions(
                    otherMeetingId, 1001
            ).isEmpty()) {

                if (System.nanoTime() >= deadline) {
                    fail("Brak rejestracji drugiego uczestnika");
                }

                Thread.sleep(25);
            }

            // Wyslanie pytania na pierwszym spotkaniu
            chatService.sendQuestion(
                    meetingId,
                    token,
                    "Pytanie ze spotkania A"
            );

            // Wyslanie pytania na drugim spotkaniu
            chatService.sendQuestion(
                    otherMeetingId,
                    otherToken,
                    "Pytanie ze spotkania B"
            );

            // Odebranie wiadomosci przez obu uczestnikow
            String firstReceived = firstListener.messages.poll(
                    10, TimeUnit.SECONDS
            );

            String secondReceived = secondListener.messages.poll(
                    10, TimeUnit.SECONDS
            );

            assertNotNull(firstReceived);
            assertNotNull(secondReceived);

            var firstEvent = objectMapper.readTree(firstReceived);
            var secondEvent = objectMapper.readTree(secondReceived);

            // Kontrola pierwszego spotkania
            assertEquals(
                    meetingId.toString(),
                    firstEvent.get("meetingId").asString()
            );

            assertEquals(
                    "Pytanie ze spotkania A",
                    firstEvent.get("message").get("text").asString()
            );

            // Kontrola drugiego spotkania
            assertEquals(
                    otherMeetingId.toString(),
                    secondEvent.get("meetingId").asString()
            );

            assertEquals(
                    "Pytanie ze spotkania B",
                    secondEvent.get("message").get("text").asString()
            );

            // Zakonczenie pierwszego czatu
            meetingService.endChat(meetingId, hostId);

            String ended = firstListener.messages.poll(
                    10, TimeUnit.SECONDS
            );

            assertNotNull(ended);

            assertEquals(
                    "CHAT_ENDED",
                    objectMapper.readTree(ended)
                            .get("type").asString()
            );

            assertEquals(
                    1000,
                    firstListener.closeCode.get(
                            10, TimeUnit.SECONDS
                    ).intValue()
            );

            // Drugie spotkanie nadal powinno dzialac
            assertFalse(otherSocket.isInputClosed());

            chatService.sendQuestion(
                    otherMeetingId,
                    otherToken,
                    "Drugie spotkanie nadal dziala"
            );

            String remainingMessage =
                    secondListener.messages.poll(
                            10, TimeUnit.SECONDS
                    );

            assertNotNull(remainingMessage);

            var remainingEvent =
                    objectMapper.readTree(remainingMessage);

            assertEquals(
                    "NEW_MESSAGE",
                    remainingEvent.get("type").asString()
            );

            assertEquals(
                    "Drugie spotkanie nadal dziala",
                    remainingEvent.get("message")
                            .get("text").asString()
            );

        } finally {

            // Zamkniecie dodatkowego polaczenia
            if (otherSocket != null) {
                otherSocket.abort();
            }

            // Usuniecie danych drugiego spotkania
            if (otherMeetingSaved) {

                jdbcTemplate.queryForObject(
                        "SELECT test_support.cleanup_rollback_test(?)",
                        Object.class,
                        otherMeetingId
                );
            }
        }
    }

    // Prosty klient odbierajacy zdarzenia WebSocket
    private static class TestWebSocketListener
            implements WebSocket.Listener {

        private final BlockingQueue<String> messages =
                new LinkedBlockingQueue<>();

        private final StringBuilder buffer =
                new StringBuilder();

        private final CompletableFuture<Integer> closeCode =
                new CompletableFuture<>();

        @Override
        public void onOpen(WebSocket webSocket) {

            webSocket.request(1);
        }

        @Override
        public CompletionStage<?> onText(
                WebSocket webSocket,
                CharSequence data,
                boolean last) {

            buffer.append(data);

            // Zapis calej wiadomosci
            if (last) {

                messages.offer(buffer.toString());

                buffer.setLength(0);
            }

            webSocket.request(1);

            return CompletableFuture.completedFuture(null);
        }

        // Odebranie informacji o zamknieciu polaczenia
        @Override
        public CompletionStage<?> onClose(
                WebSocket webSocket,
                int statusCode,
                String reason) {

            closeCode.complete(statusCode);

            return CompletableFuture.completedFuture(null);
        }

        // Obsluga bledu polaczenia
        @Override
        public void onError(
                WebSocket webSocket,
                Throwable error) {

            closeCode.completeExceptionally(error);
        }
    }
}