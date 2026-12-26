package agh.chatanonim.repository;

import agh.chatanonim.model.AnonymousParticipant;
import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;
import agh.chatanonim.model.BlockReason;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class AnonymousParticipantRepositoryTest {

    @Autowired
    private AnonymousParticipantRepository participantRepository;

    @Autowired
    private MeetingRepository meetingRepository;

    private Meeting meeting;

    // Przykladowe hashe tokenow do testow
    private final String hash1 = "a".repeat(64);
    private final String hash2 = "b".repeat(64);
    private final String hash3 = "c".repeat(64);

    // Tworzenie spotkania przed kazdym testem
    @BeforeEach
    void setUp() {

        meeting = new Meeting("Testowe spotkanie",
                UUID.randomUUID());

        meetingRepository.save(meeting);

        meetingRepository.updateStatus(
                meeting.getId(), MeetingStatus.CHAT);
    }

    // Test 1 - zapis i odczyt anonimowego uczestnika
    @Test
    void shouldSaveAndFindParticipant() {

        AnonymousParticipant participant =
                new AnonymousParticipant(
                        meeting.getId(), 1234, hash1);

        participantRepository.save(participant);

        Optional<AnonymousParticipant> result =
                participantRepository.findByMeetingIdAndAnonymousId(
                        meeting.getId(), 1234);

        assertTrue(result.isPresent());

        assertEquals(meeting.getId(),
                result.get().getMeetingId());

        assertEquals(1234, result.get().getAnonymousId());
        assertEquals(hash1, result.get().getTokenHash());
        assertFalse(result.get().isBlocked());
    }

    // Test 2 - wyszukiwanie po hashu tokenu
    @Test
    void shouldFindParticipantByTokenHash() {

        AnonymousParticipant participant =
                new AnonymousParticipant(
                        meeting.getId(), 1234, hash1);

        participantRepository.save(participant);

        Optional<AnonymousParticipant> result =
                participantRepository.findByMeetingIdAndTokenHash(
                        meeting.getId(), hash1);

        assertTrue(result.isPresent());
        assertEquals(1234, result.get().getAnonymousId());

        // Sprawdzenie nieprawidlowego tokenu
        Optional<AnonymousParticipant> wrongToken =
                participantRepository.findByMeetingIdAndTokenHash(
                        meeting.getId(), hash2);

        assertTrue(wrongToken.isEmpty());
    }

    // Test 3 - pobieranie uczestnikow danego spotkania
    @Test
    void shouldFindParticipantsByMeetingId() {

        AnonymousParticipant p1 =
                new AnonymousParticipant(
                        meeting.getId(), 1234, hash1);

        AnonymousParticipant p2 =
                new AnonymousParticipant(
                        meeting.getId(), 5678, hash2);

        participantRepository.save(p1);
        participantRepository.save(p2);

        // Utworzenie drugiego spotkania
        Meeting otherMeeting = new Meeting(
                "Drugie spotkanie", UUID.randomUUID());

        meetingRepository.save(otherMeeting);

        meetingRepository.updateStatus(
                otherMeeting.getId(), MeetingStatus.CHAT);

        AnonymousParticipant p3 =
                new AnonymousParticipant(
                        otherMeeting.getId(), 9012, hash3);

        participantRepository.save(p3);

        List<AnonymousParticipant> participants =
                participantRepository.findByMeetingId(
                        meeting.getId());

        assertEquals(2, participants.size());

        for (AnonymousParticipant participant : participants) {

            assertEquals(meeting.getId(),
                    participant.getMeetingId());

            assertNotEquals(9012,
                    participant.getAnonymousId());
        }
    }

    // Test 4 - blokowanie uczestnika
    @Test
    void shouldBlockParticipant() {

        AnonymousParticipant participant =
                new AnonymousParticipant(
                        meeting.getId(), 1234, hash1);

        participantRepository.save(participant);

        participantRepository.blockParticipant(
                meeting.getId(),
                1234,
                BlockReason.MANUAL
        );

        Optional<AnonymousParticipant> result =
                participantRepository.findByMeetingIdAndAnonymousId(
                        meeting.getId(), 1234);

        assertTrue(result.isPresent());
        assertTrue(result.get().isBlocked());
        assertEquals(
                BlockReason.MANUAL,
                result.get().getBlockReason()
        );
    }
    @Test
    void shouldSaveAndReadSpamBlockReason() {

        AnonymousParticipant participant =
                new AnonymousParticipant(
                        meeting.getId(), 1234, hash1
                );

        participantRepository.save(participant);

        participantRepository.blockParticipant(
                meeting.getId(),
                1234,
                BlockReason.SPAM
        );

        AnonymousParticipant savedParticipant =
                participantRepository
                        .findByMeetingIdAndAnonymousId(
                                meeting.getId(), 1234
                        )
                        .orElseThrow();

        assertTrue(savedParticipant.isBlocked());

        assertEquals(
                BlockReason.SPAM,
                savedParticipant.getBlockReason()
        );
    }
    @Test
    void shouldPreserveOriginalBlockReasonInDatabase() {

        AnonymousParticipant participant =
                new AnonymousParticipant(
                        meeting.getId(), 1234, hash1
                );

        participantRepository.save(participant);

        // Pierwsza blokada automatyczna
        participantRepository.blockParticipant(
                meeting.getId(),
                1234,
                BlockReason.SPAM
        );

        // Ponowna blokada reczna
        participantRepository.blockParticipant(
                meeting.getId(),
                1234,
                BlockReason.MANUAL
        );

        AnonymousParticipant savedParticipant =
                participantRepository
                        .findByMeetingIdAndAnonymousId(
                                meeting.getId(), 1234
                        )
                        .orElseThrow();

        assertEquals(
                BlockReason.SPAM,
                savedParticipant.getBlockReason()
        );
    }
    @Test
    void shouldRejectInvalidBlockReason() {

        AnonymousParticipant participant =
                new AnonymousParticipant(
                        meeting.getId(), 1234, hash1
                );

        participantRepository.save(participant);

        // Brak przyczyny
        assertThrows(IllegalArgumentException.class, () ->
                participantRepository.blockParticipant(
                        meeting.getId(), 1234, null
                )
        );

        // UNKNOWN jest przeznaczone dla starszych danych
        assertThrows(IllegalArgumentException.class, () ->
                participantRepository.blockParticipant(
                        meeting.getId(), 1234, BlockReason.UNKNOWN
                )
        );

        AnonymousParticipant savedParticipant =
                participantRepository
                        .findByMeetingIdAndAnonymousId(
                                meeting.getId(), 1234
                        )
                        .orElseThrow();

        assertFalse(savedParticipant.isBlocked());
        assertNull(savedParticipant.getBlockReason());
    }
    @Test
    void shouldReadUnknownBlockReason() {

        AnonymousParticipant participant =
                new AnonymousParticipant(
                        meeting.getId(),
                        1234,
                        hash1,
                        BlockReason.UNKNOWN
                );

        participantRepository.save(participant);

        AnonymousParticipant savedParticipant =
                participantRepository
                        .findByMeetingIdAndAnonymousId(
                                meeting.getId(), 1234
                        )
                        .orElseThrow();

        assertTrue(savedParticipant.isBlocked());

        assertEquals(
                BlockReason.UNKNOWN,
                savedParticipant.getBlockReason()
        );
    }
}