package agh.chatanonim.service;

import agh.chatanonim.model.AnonymousParticipant;
import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;
import agh.chatanonim.repository.AnonymousParticipantRepository;
import agh.chatanonim.repository.MeetingRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class AnonymousParticipantServiceTest {

    @Autowired
    private AnonymousParticipantService participantService;

    @Autowired
    private AnonymousParticipantRepository participantRepository;

    @Autowired
    private MeetingService meetingService;

    @Autowired
    private TokenService tokenService;

    @Autowired
    private MeetingRepository meetingRepository;

    private UUID hostId;
    private Meeting meeting;
    private String token;

    // Przygotowanie spotkania i anonimowego uczestnika
    @BeforeEach
    void setUp() {

        hostId = UUID.randomUUID();

        meeting = meetingService.createMeeting(
                "Testowe spotkanie", hostId);

        token = participantService.createParticipant(
                meeting.getId());
    }

    // Test 1 - utworzenie anonimowego uczestnika
    @Test
    void shouldCreateParticipant() {

        assertNotNull(token);
        assertTrue(tokenService.isValidTokenFormat(token));

        List<AnonymousParticipant> participants =
                participantRepository.findByMeetingId(
                        meeting.getId());

        assertEquals(1, participants.size());

        assertFalse(participants.getFirst().isBlocked());

        assertEquals(meeting.getId(),
                participants.getFirst().getMeetingId());
    }

    // Test 2 - poprawny zakres anonimowego ID
    @Test
    void shouldGenerateIdInCorrectRange() {

        List<AnonymousParticipant> participants =
                participantRepository.findByMeetingId(
                        meeting.getId());

        int id = participants.getFirst().getAnonymousId();

        assertTrue(id >= 1000 && id <= 9999);
    }

    // Test 3 - unikalne anonimowe ID
    @Test
    void shouldGenerateUniqueAnonymousIds() {

        participantService.createParticipant(
                meeting.getId());

        List<AnonymousParticipant> participants =
                participantRepository.findByMeetingId(
                        meeting.getId());

        assertEquals(2, participants.size());

        assertNotEquals(
                participants.getFirst().getAnonymousId(),
                participants.get(1).getAnonymousId());
    }

    // Test 4 - generowanie różnych tokenów
    @Test
    void shouldGenerateDifferentTokens() {

        String secondToken =
                participantService.createParticipant(
                        meeting.getId());

        assertNotEquals(token, secondToken);
    }

    // Test 5 - przechowywanie wyłącznie skrótu tokenu
    @Test
    void shouldStoreOnlyTokenHash() {

        List<AnonymousParticipant> participants =
                participantRepository.findByMeetingId(
                        meeting.getId());

        AnonymousParticipant participant =
                participants.getFirst();

        String savedHash = participant.getTokenHash();

        String expectedHash = tokenService.hashToken(token);

        assertEquals(expectedHash, savedHash);
        assertNotEquals(token, savedHash);
        assertEquals(64, savedHash.length());
    }

    // Test 6 - poprawne uwierzytelnienie uczestnika
    @Test
    void shouldAuthenticateParticipant() {

        meetingRepository.updateStatus(
                meeting.getId(), MeetingStatus.CHAT);

        int anonymousId =
                participantService.authenticateParticipant(
                        meeting.getId(), token);

        AnonymousParticipant participant =
                participantRepository.findByMeetingId(
                        meeting.getId()).getFirst();

        assertEquals(participant.getAnonymousId(), anonymousId);
    }

    // Test 7 - odrzucenie nieprawidłowego formatu tokenu
    @Test
    void shouldRejectInvalidTokenFormat() {

        meetingRepository.updateStatus(
                meeting.getId(), MeetingStatus.CHAT);

        assertThrows(SecurityException.class, () -> {
            participantService.authenticateParticipant(
                    meeting.getId(), "niepoprawny_token");
        });

        assertThrows(SecurityException.class, () -> {
            participantService.authenticateParticipant(
                    meeting.getId(), null);
        });
    }

    // Test 8 - odrzucenie nieznanego tokenu
    @Test
    void shouldRejectUnknownToken() {

        meetingRepository.updateStatus(
                meeting.getId(), MeetingStatus.CHAT);

        String wrongToken = tokenService.generateToken();

        assertThrows(SecurityException.class, () -> {
            participantService.authenticateParticipant(
                    meeting.getId(), wrongToken);
        });
    }

    // Test 9 - odrzucenie tokenu z innego spotkania
    @Test
    void shouldRejectTokenFromAnotherMeeting() {

        Meeting otherMeeting = meetingService.createMeeting(
                "Drugie spotkanie", hostId);

        String otherToken =
                participantService.createParticipant(
                        otherMeeting.getId());

        meetingRepository.updateStatus(
                meeting.getId(), MeetingStatus.CHAT);

        meetingRepository.updateStatus(
                otherMeeting.getId(), MeetingStatus.CHAT);

        assertThrows(SecurityException.class, () -> {
            participantService.authenticateParticipant(
                    otherMeeting.getId(), token);
        });

        assertThrows(SecurityException.class, () -> {
            participantService.authenticateParticipant(
                    meeting.getId(), otherToken);
        });
    }

    // Test 10 - brak dostępu podczas rejestracji
    @Test
    void shouldRejectAuthenticationDuringRegistration() {

        assertThrows(SecurityException.class, () -> {
            participantService.authenticateParticipant(
                    meeting.getId(), token);
        });
    }

    // Test 11 - uwierzytelnianie podczas ankiety
    @Test
    void shouldAuthenticateDuringSurvey() {

        meetingRepository.updateStatus(
                meeting.getId(), MeetingStatus.CHAT);

        meetingService.changeStatus(
                meeting.getId(), hostId, MeetingStatus.SURVEY);

        int anonymousId =
                participantService.authenticateParticipant(
                        meeting.getId(), token);

        int expectedId = participantRepository.findByMeetingId(
                meeting.getId()).getFirst().getAnonymousId();

        assertEquals(expectedId, anonymousId);
    }

    // Test 12 - brak dostępu po zakończeniu spotkania
    @Test
    void shouldRejectAuthenticationAfterMeetingFinished() {

        UUID id = meeting.getId();

        meetingRepository.updateStatus(
                id, MeetingStatus.CHAT);

        meetingService.changeStatus(
                id, hostId, MeetingStatus.SURVEY);

        meetingService.changeStatus(
                id, hostId, MeetingStatus.FINISHED);

        assertThrows(SecurityException.class, () -> {
            participantService.authenticateParticipant(
                    id, token);
        });
    }

    // Test 13 - brak dostępu dla zablokowanego uczestnika
    @Test
    void shouldRejectBlockedParticipant() {

        meetingRepository.updateStatus(
                meeting.getId(), MeetingStatus.CHAT);

        int anonymousId =
                participantService.authenticateParticipant(
                        meeting.getId(), token);

        participantService.blockParticipant(
                meeting.getId(), anonymousId, hostId);

        assertThrows(SecurityException.class, () -> {
            participantService.authenticateParticipant(
                    meeting.getId(), token);
        });
    }

    // Test 14 - brak możliwości dodania uczestnika po starcie
    @Test
    void shouldPreventCreatingParticipantAfterChatStarted() {

        meetingRepository.updateStatus(
                meeting.getId(), MeetingStatus.CHAT);

        assertThrows(IllegalStateException.class, () -> {
            participantService.createParticipant(
                    meeting.getId());
        });

        List<AnonymousParticipant> participants =
                participantRepository.findByMeetingId(
                        meeting.getId());

        assertEquals(1, participants.size());
    }
    // Test 15 - proba blokowania przez obcego prowadzacego
    @Test
    void shouldRejectBlockingByAnotherHost() {

        meetingRepository.updateStatus(
                meeting.getId(), MeetingStatus.CHAT);

        UUID anotherHostId = UUID.randomUUID();

        int anonymousId = participantService.authenticateParticipant(
                meeting.getId(), token);

        assertThrows(SecurityException.class, () -> {
            participantService.blockParticipant(
                    meeting.getId(), anonymousId, anotherHostId);
        });

        AnonymousParticipant participant = participantRepository
                .findByMeetingIdAndAnonymousId(
                        meeting.getId(), anonymousId)
                .orElseThrow();

        assertFalse(participant.isBlocked());
    }
    // Test 16 - proba blokowania podczas rejestracji
    @Test
    void shouldRejectBlockingDuringRegistration() {

        int anonymousId = participantRepository
                .findByMeetingId(meeting.getId())
                .getFirst()
                .getAnonymousId();

        assertThrows(IllegalStateException.class, () -> {
            participantService.blockParticipant(
                    meeting.getId(), anonymousId, hostId);
        });

        assertFalse(participantRepository
                .findByMeetingIdAndAnonymousId(
                        meeting.getId(), anonymousId)
                .orElseThrow()
                .isBlocked());
    }
    // Test 17 - proba blokowania podczas ankiety
    @Test
    void shouldRejectBlockingDuringSurvey() {

        meetingRepository.updateStatus(
                meeting.getId(), MeetingStatus.CHAT);

        meetingService.changeStatus(
                meeting.getId(), hostId, MeetingStatus.SURVEY);

        int anonymousId = participantService.authenticateParticipant(
                meeting.getId(), token);

        assertThrows(IllegalStateException.class, () -> {
            participantService.blockParticipant(
                    meeting.getId(), anonymousId, hostId);
        });

        assertFalse(participantRepository
                .findByMeetingIdAndAnonymousId(
                        meeting.getId(), anonymousId)
                .orElseThrow()
                .isBlocked());
    }
    // Test 18 - proba blokowania po zakonczeniu spotkania
    @Test
    void shouldRejectBlockingAfterMeetingFinished() {

        UUID id = meeting.getId();

        meetingRepository.updateStatus(
                id, MeetingStatus.CHAT);

        int anonymousId = participantService.authenticateParticipant(
                id, token);

        meetingService.changeStatus(
                id, hostId, MeetingStatus.SURVEY);

        meetingService.changeStatus(
                id, hostId, MeetingStatus.FINISHED);

        assertThrows(IllegalStateException.class, () -> {
            participantService.blockParticipant(
                    id, anonymousId, hostId);
        });

        assertFalse(participantRepository
                .findByMeetingIdAndAnonymousId(id, anonymousId)
                .orElseThrow()
                .isBlocked());
    }
    // Test 19 - proba blokowania nieistniejacego uczestnika
    @Test
    void shouldRejectBlockingNonExistingParticipant() {

        meetingRepository.updateStatus(
                meeting.getId(), MeetingStatus.CHAT);

        int nonExistingId = 10000;

        assertThrows(IllegalArgumentException.class, () -> {
            participantService.blockParticipant(
                    meeting.getId(), nonExistingId, hostId);
        });
    }
    // Test 20 - proba blokowania uczestnika z innego spotkania
    @Test
    void shouldRejectBlockingParticipantFromAnotherMeeting() {

        Meeting otherMeeting = meetingService.createMeeting(
                "Drugie spotkanie", hostId);

        meetingRepository.updateStatus(
                meeting.getId(), MeetingStatus.CHAT);

        meetingRepository.updateStatus(
                otherMeeting.getId(), MeetingStatus.CHAT);

        int anonymousId = participantService.authenticateParticipant(
                meeting.getId(), token);

        assertThrows(IllegalArgumentException.class, () -> {
            participantService.blockParticipant(
                    otherMeeting.getId(), anonymousId, hostId);
        });

        AnonymousParticipant participant = participantRepository
                .findByMeetingIdAndAnonymousId(
                        meeting.getId(), anonymousId)
                .orElseThrow();

        assertFalse(participant.isBlocked());
    }
    @Test
    void shouldAutomaticallyBlockParticipantForSpam() {

        meetingRepository.updateStatus(
                meeting.getId(), MeetingStatus.CHAT
        );

        int anonymousId = participantService
                .authenticateParticipant(
                        meeting.getId(), token
                );

        // Automatyczne zablokowanie uczestnika
        participantService.blockParticipantForSpam(
                meeting.getId(), anonymousId
        );

        // Odczyt uczestnika z bazy
        AnonymousParticipant participant = participantRepository
                .findByMeetingIdAndAnonymousId(
                        meeting.getId(), anonymousId
                )
                .orElseThrow();

        assertTrue(participant.isBlocked());

        // Ponowna proba uzyskania dostepu
        assertThrows(SecurityException.class, () ->
                participantService.authenticateParticipant(
                        meeting.getId(), token
                )
        );
    }
    @Test
    void shouldRejectSpamBlockingDuringRegistration() {

        AnonymousParticipant participant = participantRepository
                .findByMeetingId(meeting.getId())
                .getFirst();

        assertThrows(IllegalStateException.class, () ->
                participantService.blockParticipantForSpam(
                        meeting.getId(),
                        participant.getAnonymousId()
                )
        );
    }
    @Test
    void shouldRejectSurveyAccessAfterSpamBlock() {

        meetingRepository.updateStatus(
                meeting.getId(), MeetingStatus.CHAT
        );

        int anonymousId = participantService
                .authenticateParticipant(
                        meeting.getId(), token
                );

        participantService.blockParticipantForSpam(
                meeting.getId(), anonymousId
        );

        // Zakonczenie czatu i rozpoczecie ankiety
        meetingRepository.updateStatus(
                meeting.getId(), MeetingStatus.SURVEY
        );

        // Zablokowany uczestnik nie moze sie uwierzytelnic
        assertThrows(SecurityException.class, () ->
                participantService.authenticateParticipant(
                        meeting.getId(), token
                )
        );
    }
}