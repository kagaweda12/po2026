package agh.chatanonim.service;

import agh.chatanonim.model.AnonymousParticipant;
import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;
import agh.chatanonim.repository.AnonymousParticipantRepository;
import agh.chatanonim.repository.MeetingRepository;
import agh.chatanonim.repository.MessageRepository;
import agh.chatanonim.model.BlockReason;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class AntiSpamServiceTest {

    @Autowired
    private ChatService chatService;

    @Autowired
    private MeetingService meetingService;

    @Autowired
    private MeetingRepository meetingRepository;

    @Autowired
    private MessageRepository messageRepository;

    @Autowired
    private AnonymousParticipantService participantService;

    @Autowired
    private AnonymousParticipantRepository participantRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private Meeting meeting;
    private UUID hostId;

    private String firstToken;
    private String secondToken;

    private int firstId;
    private int secondId;

    // Przygotowanie spotkania i dwoch uczestnikow
    @BeforeEach
    void setUp() {

        hostId = UUID.randomUUID();

        meeting = meetingService.createMeeting(
                "Test antyspamu", hostId
        );

        firstToken = participantService.createParticipant(
                meeting.getId()
        );

        secondToken = participantService.createParticipant(
                meeting.getId()
        );

        meetingRepository.updateStatus(
                meeting.getId(), MeetingStatus.CHAT
        );

        firstId = participantService.authenticateParticipant(
                meeting.getId(), firstToken
        );

        secondId = participantService.authenticateParticipant(
                meeting.getId(), secondToken
        );
    }

    // Metoda pomocnicza wysylajaca trzy wiadomosci
    private void sendThreeMessages(String token) {

        for (int i = 1; i <= 3; i++) {

            chatService.sendQuestion(
                    meeting.getId(),
                    token,
                    "Pytanie numer " + i
            );
        }
    }
    @Test
    void shouldAllowThreeMessages() {

        sendThreeMessages(firstToken);

        assertEquals(3, messageRepository
                .findByMeetingIdOrderByCreatedAtAsc(
                        meeting.getId()
                ).size());

        AnonymousParticipant participant = participantRepository
                .findByMeetingIdAndAnonymousId(
                        meeting.getId(), firstId
                )
                .orElseThrow();

        assertFalse(participant.isBlocked());
    }
    @Test
    void shouldDetectSpamOnFourthMessage() {

        sendThreeMessages(firstToken);

        assertThrows(SpamDetectedException.class, () ->
                chatService.sendQuestion(
                        meeting.getId(),
                        firstToken,
                        "Czwarta wiadomosc"
                )
        );
    }
    @Test
    void shouldBlockParticipantAfterSpamDetection() {

        sendThreeMessages(firstToken);

        assertThrows(SpamDetectedException.class, () ->
                chatService.sendQuestion(
                        meeting.getId(),
                        firstToken,
                        "Spam"
                )
        );

        AnonymousParticipant participant = participantRepository
                .findByMeetingIdAndAnonymousId(
                        meeting.getId(), firstId
                )
                .orElseThrow();

        assertTrue(participant.isBlocked());
    }
    @Test
    void shouldNotSaveSpamMessage() {

        sendThreeMessages(firstToken);

        assertThrows(SpamDetectedException.class, () ->
                chatService.sendQuestion(
                        meeting.getId(),
                        firstToken,
                        "Niedozwolona wiadomosc"
                )
        );

        assertEquals(3, messageRepository
                .findByMeetingIdOrderByCreatedAtAsc(
                        meeting.getId()
                ).size());
    }
    @Test
    void shouldRejectFurtherMessagesAfterBlocking() {

        sendThreeMessages(firstToken);

        assertThrows(SpamDetectedException.class, () ->
                chatService.sendQuestion(
                        meeting.getId(),
                        firstToken,
                        "Czwarta wiadomosc"
                )
        );

        assertThrows(SecurityException.class, () ->
                chatService.sendQuestion(
                        meeting.getId(),
                        firstToken,
                        "Kolejna proba wyslania"
                )
        );
    }
    @Test
    void shouldNotBlockOtherParticipants() {

        sendThreeMessages(firstToken);

        assertThrows(SpamDetectedException.class, () ->
                chatService.sendQuestion(
                        meeting.getId(),
                        firstToken,
                        "Spam"
                )
        );

        // Drugi uczestnik nadal moze pisac
        assertDoesNotThrow(() ->
                chatService.sendQuestion(
                        meeting.getId(),
                        secondToken,
                        "Poprawna wiadomosc"
                )
        );

        AnonymousParticipant secondParticipant =
                participantRepository
                        .findByMeetingIdAndAnonymousId(
                                meeting.getId(), secondId
                        )
                        .orElseThrow();

        assertFalse(secondParticipant.isBlocked());

        assertEquals(4, messageRepository
                .findByMeetingIdOrderByCreatedAtAsc(
                        meeting.getId()
                ).size());
    }
    @Test
    void shouldCountMessageLimitsIndependently() {

        sendThreeMessages(firstToken);
        sendThreeMessages(secondToken);

        assertEquals(6, messageRepository
                .findByMeetingIdOrderByCreatedAtAsc(
                        meeting.getId()
                ).size());

        assertEquals(3, messageRepository
                .countRecentMessagesByAuthor(
                        meeting.getId(), firstId, 60
                ));

        assertEquals(3, messageRepository
                .countRecentMessagesByAuthor(
                        meeting.getId(), secondId, 60
                ));
    }
    @Test
    void shouldAllowMessagesAfterTimeWindowExpires() {

        // Zapis trzech wiadomosci sprzed 90 sekund
        for (int i = 1; i <= 3; i++) {

            jdbcTemplate.update("""
                INSERT INTO session.message
                (id, meeting_id, author_id, text, created_at)
                VALUES (?, ?, ?, ?,
                        CURRENT_TIMESTAMP - INTERVAL '90 seconds')
                """,
                    UUID.randomUUID(),
                    meeting.getId(),
                    firstId,
                    "Stara wiadomosc " + i
            );
        }

        // Wyslanie aktualnej wiadomosci
        assertDoesNotThrow(() ->
                chatService.sendQuestion(
                        meeting.getId(),
                        firstToken,
                        "Nowa wiadomosc"
                )
        );

        // Wszystkie wiadomosci w historii
        assertEquals(4, messageRepository
                .findByMeetingIdOrderByCreatedAtAsc(
                        meeting.getId()
                ).size());

        // Tylko jedna wiadomosc w ostatnich 60 sekundach
        assertEquals(1, messageRepository
                .countRecentMessagesByAuthor(
                        meeting.getId(), firstId, 60
                ));
    }
    @Test
    void shouldRejectHistoryAccessAfterSpamDetection() {

        sendThreeMessages(firstToken);

        assertThrows(SpamDetectedException.class, () ->
                chatService.sendQuestion(
                        meeting.getId(),
                        firstToken,
                        "Spam"
                )
        );

        assertThrows(SecurityException.class, () ->
                chatService.getMessagesForParticipant(
                        meeting.getId(), firstToken
                )
        );

        // Pozostali uczestnicy nadal widza historie
        assertEquals(3, chatService
                .getMessagesForParticipant(
                        meeting.getId(), secondToken
                ).size());
    }
    @Test
    void shouldAssignSpamReasonAfterExceedingLimit() {

        sendThreeMessages(firstToken);

        assertThrows(SpamDetectedException.class, () ->
                chatService.sendQuestion(
                        meeting.getId(),
                        firstToken,
                        "Czwarta wiadomosc"
                )
        );

        AnonymousParticipant participant =
                participantRepository
                        .findByMeetingIdAndAnonymousId(
                                meeting.getId(), firstId
                        )
                        .orElseThrow();

        assertTrue(participant.isBlocked());

        assertEquals(
                BlockReason.SPAM,
                participant.getBlockReason()
        );
    }
    @Test
    void shouldDistinguishManualAndSpamBlocks() {

        // Pierwszy uczestnik przekracza limit
        sendThreeMessages(firstToken);

        assertThrows(SpamDetectedException.class, () ->
                chatService.sendQuestion(
                        meeting.getId(),
                        firstToken,
                        "Spam"
                )
        );

        // Drugi uczestnik jest blokowany przez prowadzacego
        participantService.blockParticipant(
                meeting.getId(),
                secondId,
                hostId
        );

        AnonymousParticipant firstParticipant =
                participantRepository
                        .findByMeetingIdAndAnonymousId(
                                meeting.getId(), firstId
                        )
                        .orElseThrow();

        AnonymousParticipant secondParticipant =
                participantRepository
                        .findByMeetingIdAndAnonymousId(
                                meeting.getId(), secondId
                        )
                        .orElseThrow();

        assertTrue(firstParticipant.isBlocked());
        assertTrue(secondParticipant.isBlocked());

        assertEquals(
                BlockReason.SPAM,
                firstParticipant.getBlockReason()
        );

        assertEquals(
                BlockReason.MANUAL,
                secondParticipant.getBlockReason()
        );
    }
}