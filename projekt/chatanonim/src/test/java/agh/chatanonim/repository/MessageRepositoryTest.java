package agh.chatanonim.repository;

import agh.chatanonim.model.AnonymousParticipant;
import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;
import agh.chatanonim.model.Message;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class MessageRepositoryTest {

    @Autowired
    private MessageRepository messageRepository;

    @Autowired
    private MeetingRepository meetingRepository;

    @Autowired
    private AnonymousParticipantRepository participantRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Meeting meeting;

    // Przygotowanie spotkania i uczestnika
    @BeforeEach
    void setUp() {

        meeting = new Meeting("Testowe spotkanie",
                UUID.randomUUID());

        meetingRepository.save(meeting);

        meetingRepository.updateStatus(
                meeting.getId(), MeetingStatus.CHAT);

        AnonymousParticipant participant =
                new AnonymousParticipant(
                        meeting.getId(), 1234, "a".repeat(64));

        participantRepository.save(participant);
    }

    // Test 1 - zapis i odczyt wiadomosci uczestnika
    @Test
    void shouldSaveAndFindMessage() {

        Message message = new Message(
                meeting.getId(), 1234, null,
                "Kiedy odbedzie sie kolokwium?");

        messageRepository.save(message);

        Optional<Message> result =
                messageRepository.findById(message.getId());

        assertTrue(result.isPresent());

        assertEquals(message.getId(), result.get().getId());
        assertEquals(meeting.getId(), result.get().getMeetingId());
        assertEquals(1234, result.get().getAuthorId());

        assertEquals("Kiedy odbedzie sie kolokwium?",
                result.get().getText());

        assertNull(result.get().getReplyToId());
        assertFalse(result.get().isHostMessage());
    }

    // Test 2 - odpowiedz prowadzacego na pytanie
    @Test
    void shouldSaveHostReply() {

        Message question = new Message(
                meeting.getId(), 1234, null,
                "Kiedy odbedzie sie kolokwium?");

        messageRepository.save(question);

        Message reply = new Message(
                meeting.getId(), null, question.getId(),
                "W przyszly poniedzialek.");

        messageRepository.save(reply);

        Optional<Message> result =
                messageRepository.findById(reply.getId());

        assertTrue(result.isPresent());

        assertNull(result.get().getAuthorId());
        assertTrue(result.get().isHostMessage());

        assertEquals(question.getId(),
                result.get().getReplyToId());

        assertEquals("W przyszly poniedzialek.",
                result.get().getText());
    }

    // Test 3 - pobieranie historii czatu
    @Test
    void shouldFindMessagesByMeetingId() {

        Message m1 = new Message(
                meeting.getId(), 1234, null,
                "Pierwsze pytanie");

        Message m2 = new Message(
                meeting.getId(), 1234, null,
                "Drugie pytanie");

        messageRepository.save(m1);
        messageRepository.save(m2);

        List<Message> messages =
                messageRepository.findByMeetingIdOrderByCreatedAtAsc(
                        meeting.getId());

        assertEquals(2, messages.size());

        for (Message message : messages) {
            assertEquals(meeting.getId(), message.getMeetingId());
        }

        assertTrue(messages.stream()
                .anyMatch(m -> m.getId().equals(m1.getId())));

        assertTrue(messages.stream()
                .anyMatch(m -> m.getId().equals(m2.getId())));
    }

    // Test 4 - liczenie wiadomosci na potrzeby antyspamu
    @Test
    void shouldCountRecentMessagesByAuthor() {

        Message m1 = new Message(
                meeting.getId(), 1234, null, "Pytanie 1");

        Message m2 = new Message(
                meeting.getId(), 1234, null, "Pytanie 2");

        Message m3 = new Message(
                meeting.getId(), 1234, null, "Pytanie 3");

        messageRepository.save(m1);
        messageRepository.save(m2);
        messageRepository.save(m3);

        // Odpowiedz prowadzacego
        Message reply = new Message(
                meeting.getId(), null, m1.getId(),
                "Odpowiedz prowadzacego");

        messageRepository.save(reply);

        int count = messageRepository.countRecentMessagesByAuthor(
                meeting.getId(), 1234, 60);

        assertEquals(3, count);
    }
    // Test 5 - niezalezne liczenie wiadomosci uczestnikow
    @Test
    void shouldCountMessagesOnlyForSelectedParticipant() {

        // Dodanie drugiego uczestnika
        AnonymousParticipant secondParticipant =
                new AnonymousParticipant(
                        meeting.getId(), 5678, "b".repeat(64)
                );

        participantRepository.save(secondParticipant);

        // Wiadomosci pierwszego uczestnika
        messageRepository.save(new Message(
                meeting.getId(), 1234, null, "Pytanie 1"
        ));

        messageRepository.save(new Message(
                meeting.getId(), 1234, null, "Pytanie 2"
        ));

        // Wiadomosc drugiego uczestnika
        messageRepository.save(new Message(
                meeting.getId(), 5678, null, "Pytanie 3"
        ));

        // Sprawdzenie liczby wiadomosci
        assertEquals(2,
                messageRepository.countRecentMessagesByAuthor(
                        meeting.getId(), 1234, 60
                )
        );

        assertEquals(1,
                messageRepository.countRecentMessagesByAuthor(
                        meeting.getId(), 5678, 60
                )
        );
    }
    // Test 6 - niezalezne liczenie wiadomosci w roznych spotkaniach
    @Test
    void shouldNotCountMessagesFromAnotherMeeting() {

        // Utworzenie drugiego spotkania
        Meeting secondMeeting = new Meeting(
                "Drugie spotkanie", UUID.randomUUID()
        );

        meetingRepository.save(secondMeeting);

        meetingRepository.updateStatus(
                secondMeeting.getId(), MeetingStatus.CHAT
        );

        // Ten sam anonimowy numer ID w drugim spotkaniu
        AnonymousParticipant secondParticipant =
                new AnonymousParticipant(
                        secondMeeting.getId(), 1234, "b".repeat(64)
                );

        participantRepository.save(secondParticipant);

        // Wiadomosc w pierwszym spotkaniu
        messageRepository.save(new Message(
                meeting.getId(), 1234, null, "Pytanie 1"
        ));

        // Wiadomosci w drugim spotkaniu
        messageRepository.save(new Message(
                secondMeeting.getId(), 1234, null, "Pytanie 2"
        ));

        messageRepository.save(new Message(
                secondMeeting.getId(), 1234, null, "Pytanie 3"
        ));

        // Sprawdzenie niezaleznosci spotkan
        assertEquals(1,
                messageRepository.countRecentMessagesByAuthor(
                        meeting.getId(), 1234, 60
                )
        );

        assertEquals(2,
                messageRepository.countRecentMessagesByAuthor(
                        secondMeeting.getId(), 1234, 60
                )
        );
    }
    // Test 7 - pomijanie starszych wiadomosci
    @Test
    void shouldIgnoreMessagesOutsideTimeWindow() {

        // Dodanie wiadomosci sprzed 90 sekund
        jdbcTemplate.update("""
            INSERT INTO session.message
            (id, meeting_id, author_id, text, created_at)
            VALUES (?, ?, ?, ?,
                    CURRENT_TIMESTAMP - INTERVAL '90 seconds')
            """,
                UUID.randomUUID(),
                meeting.getId(),
                1234,
                "Stara wiadomosc"
        );

        // Dodanie aktualnej wiadomosci
        messageRepository.save(new Message(
                meeting.getId(),
                1234,
                null,
                "Nowa wiadomosc"
        ));

        // Ostatnie 60 sekund - jedna wiadomosc
        assertEquals(1,
                messageRepository.countRecentMessagesByAuthor(
                        meeting.getId(), 1234, 60
                )
        );

        // Ostatnie 120 sekund - dwie wiadomosci
        assertEquals(2,
                messageRepository.countRecentMessagesByAuthor(
                        meeting.getId(), 1234, 120
                )
        );
    }
    // Test 8 - brak wiadomosci uczestnika
    @Test
    void shouldReturnZeroWhenParticipantHasNoMessages() {

        int count = messageRepository
                .countRecentMessagesByAuthor(
                        meeting.getId(), 1234, 60
                );

        assertEquals(0, count);
    }
    // Test 9 - kolejnosc wiadomosci o identycznym czasie
    @Test
    void shouldPreserveMessageOrderWithSameTimestamp() {

        UUID firstId = UUID.randomUUID();
        UUID secondId = UUID.randomUUID();
        UUID thirdId = UUID.randomUUID();

        // Pierwsza wiadomosc
        jdbcTemplate.update("""
            INSERT INTO session.message
            (id, meeting_id, author_id, text, created_at)
            VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP)
            """,
                firstId,
                meeting.getId(),
                1234,
                "Pierwsza wiadomosc"
        );

        // Druga wiadomosc
        jdbcTemplate.update("""
            INSERT INTO session.message
            (id, meeting_id, author_id, text, created_at)
            VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP)
            """,
                secondId,
                meeting.getId(),
                1234,
                "Druga wiadomosc"
        );

        // Trzecia wiadomosc
        jdbcTemplate.update("""
            INSERT INTO session.message
            (id, meeting_id, author_id, text, created_at)
            VALUES (?, ?, ?, ?, CURRENT_TIMESTAMP)
            """,
                thirdId,
                meeting.getId(),
                1234,
                "Trzecia wiadomosc"
        );

        // Pobranie historii
        List<Message> messages = messageRepository
                .findByMeetingIdOrderByCreatedAtAsc(
                        meeting.getId()
                );

        assertEquals(3, messages.size());

        // Sprawdzenie kolejnosci
        assertEquals(firstId, messages.getFirst().getId());
        assertEquals(secondId, messages.get(1).getId());
        assertEquals(thirdId, messages.getLast().getId());
    }
    // Test 10 - automatyczne generowanie numerow wiadomosci
    @Test
    void shouldGenerateIncreasingMessageOrder() {

        Message firstMessage = new Message(
                meeting.getId(),
                1234,
                null,
                "Pierwsza wiadomosc"
        );

        Message secondMessage = new Message(
                meeting.getId(),
                1234,
                null,
                "Druga wiadomosc"
        );

        messageRepository.save(firstMessage);
        messageRepository.save(secondMessage);

        // Pobranie numeru pierwszej wiadomosci
        Long firstOrder = jdbcTemplate.queryForObject("""
            SELECT message_order
            FROM session.message
            WHERE id = ?
            """,
                Long.class,
                firstMessage.getId()
        );

        // Pobranie numeru drugiej wiadomosci
        Long secondOrder = jdbcTemplate.queryForObject("""
            SELECT message_order
            FROM session.message
            WHERE id = ?
            """,
                Long.class,
                secondMessage.getId()
        );

        assertNotNull(firstOrder);
        assertNotNull(secondOrder);

        assertTrue(secondOrder > firstOrder);
    }
}