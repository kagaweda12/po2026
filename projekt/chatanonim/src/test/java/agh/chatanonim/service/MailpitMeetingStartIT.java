package agh.chatanonim.service;

import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;
import agh.chatanonim.repository.AnonymousParticipantRepository;
import agh.chatanonim.repository.MeetingRepository;
import agh.chatanonim.repository.RegistrationRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.test.context.ActiveProfiles;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles({"smtp", "mailpit"})
class MailpitMeetingStartIT {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private JavaMailSenderImpl mailSender;
    @Autowired private ObjectMapper mapper;
    @Autowired private MeetingRepository meetings;
    @Autowired private RegistrationRepository registrations;
    @Autowired private RegistrationService registrationService;
    @Autowired private MeetingStartService startService;
    @Autowired private AnonymousParticipantRepository participants;
    @Autowired private AnonymousParticipantService participantService;
    @Autowired private TokenService tokenService;
    @Autowired private ChatService chatService;

    // Bez @Transactional - sprawdzamy stan po zatwierdzeniu startu.
    @Test
    void shouldDeliverOnlyAcceptedTokensAndAllowAnonymousChat() throws Exception {
        assertEquals("chatanonim_test",
                jdbc.queryForObject("SELECT current_database()", String.class));
        assertEquals("127.0.0.1", mailSender.getHost());
        assertEquals(1025, mailSender.getPort());
        assertEquals("smtp", mailSender.getProtocol());

        UUID host = UUID.randomUUID();
        Meeting meeting = new Meeting("TEST_ROLLBACK_MAIL_" + UUID.randomUUID(), host);
        UUID id = meeting.getId();
        String suffix = id + "@student.agh.edu.pl";
        String first = "a-" + suffix;
        String second = "b-" + suffix;
        String rejected = "c-" + suffix;

        try (HttpClient http = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3)).build()) {
            // Sprawdzenie dostepu do lokalnej skrzynki przed zapisem danych.
            get(http, "messages?limit=1");
            meetings.save(meeting);
            try {
                var a = registrationService.register(id, first);
                var b = registrationService.register(id, second);
                var c = registrationService.register(id, rejected);
                registrationService.acceptRegistration(id, a.getId(), host);
                registrationService.acceptRegistration(id, b.getId(), host);
                registrationService.rejectRegistration(id, c.getId(), host);

                startService.startMeeting(id, host);

                assertEquals(MeetingStatus.CHAT, meetings.findById(id).orElseThrow().getStatus());
                assertTrue(registrations.findByMeetingId(id).isEmpty());
                assertEquals(2, participants.findByMeetingId(id).size());

                // Rozpoznajemy odbiorcow po adresach, niezaleznie od kolejnosci wysylki.
                Map<String, String> tokens = readTokens(http, id, suffix);
                assertEquals(Set.of(first, second), tokens.keySet());
                String tokenA = tokens.get(first);
                String tokenB = tokens.get(second);
                assertFalse(tokenA.equals(tokenB), "Tokeny musza byc rozne");

                int authorA = participantService.authenticateParticipant(id, tokenA);
                int authorB = participantService.authenticateParticipant(id, tokenB);
                assertNotEquals(authorA, authorB);

                // Pierwszy uczestnik pisze, drugi odczytuje to samo pytanie.
                var question = chatService.sendQuestion(id, tokenA, "Czy mnie widac?");
                var history = chatService.getMessagesForParticipant(id, tokenB);
                assertEquals(1, history.size());
                assertEquals(question.getId(), history.getFirst().getId());
                assertEquals(Integer.valueOf(authorA), history.getFirst().getAuthorId());
            } finally {
                // Usuwamy tylko dane spotkania utworzonego przez ten test.
                jdbc.queryForObject("SELECT test_support.cleanup_rollback_test(?)",
                        Object.class, id);
            }
        }
    }

    private Map<String, String> readTokens(HttpClient http, UUID id, String suffix)
            throws Exception {
        Map<String, String> tokens = new HashMap<>();
        Pattern pattern = Pattern.compile("Token dostępu:\\s*(\\S+)");

        // Mailpit moze potrzebowac chwili na udostepnienie wiadomosci.
        for (int attempt = 0; attempt < 20; attempt++) {
            tokens.clear();
            var messages = get(http, "messages?limit=100").path("messages");
            assertTrue(messages.isArray(), "Nieprawidlowa odpowiedz API Mailpit");
            for (var item : messages) {
                for (var to : item.path("To")) {
                    String address = to.path("Address").asString();
                    if (!address.endsWith(suffix)) {
                        continue;
                    }
                    assertEquals(1, item.path("To").size());
                    assertEquals(0, item.path("Cc").size());
                    assertEquals(0, item.path("Bcc").size());
                    var mail = get(http, "message/" + item.path("ID").asString());
                    String text = mail.path("Text").asString();
                    assertTrue(text.contains(id.toString()), "Brak ID spotkania");
                    var match = pattern.matcher(text);
                    assertTrue(match.find(), "Brak tokenu w tresci maila");
                    String token = match.group(1);
                    assertTrue(tokenService.isValidTokenFormat(token));
                    assertFalse(tokens.containsKey(address), "Powtorzona wysylka");
                    tokens.put(address, token);
                }
            }
            if (tokens.size() >= 2) {
                break;
            }
            Thread.sleep(250);
        }
        return tokens;
    }

    private JsonNode get(HttpClient http, String path) throws Exception {
        var request = HttpRequest.newBuilder()
                .uri(URI.create("http://127.0.0.1:8025/api/v1/" + path))
                .timeout(Duration.ofSeconds(5))
                .GET().build();
        var response = http.send(request, HttpResponse.BodyHandlers.ofString());
        assertEquals(200, response.statusCode(), "Sprawdz lokalny serwer Mailpit");
        return mapper.readTree(response.body());
    }
}
