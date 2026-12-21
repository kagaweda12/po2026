package agh.chatanonim.service;

import agh.chatanonim.model.AnonymousParticipant;
import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;

import agh.chatanonim.repository.AnonymousParticipantRepository;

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

    // Test 1 - tworzenie anonimowego uczestnika
    @Test
    void shouldCreateParticipant() {

        assertNotNull(token);
        assertTrue(tokenService.isValidTokenFormat(token));

        List<AnonymousParticipant> participants =
                participantRepository.findByMeetingId(
                        meeting.getId());

        assertEquals(1, participants.size());

        assertFalse(participants.get(0).isBlocked());

        assertEquals(meeting.getId(),
                participants.get(0).getMeetingId());
    }

    // Test 2 - zakres anonimowego ID
    @Test
    void shouldGenerateIdInCorrectRange() {

        List<AnonymousParticipant> participants =
                participantRepository.findByMeetingId(
                        meeting.getId());

        int id = participants.get(0).getAnonymousId();

        assertTrue(id >= 1000 && id <= 9999);
    }

    // Test 3 - unikalne ID uczestnikow
    @Test
    void shouldGenerateUniqueAnonymousIds() {

        participantService.createParticipant(
                meeting.getId());

        List<AnonymousParticipant> participants =
                participantRepository.findByMeetingId(
                        meeting.getId());

        assertEquals(2, participants.size());

        assertNotEquals(
                participants.get(0).getAnonymousId(),
                participants.get(1).getAnonymousId());
    }

    // Test 4 - unikalne tokeny uczestnikow
    @Test
    void shouldGenerateDifferentTokens() {

        String secondToken =
                participantService.createParticipant(
                        meeting.getId());

        assertNotEquals(token, secondToken);
    }

    // Test 5 - weryfikacja hasha zapisanego w bazie
    @Test
    void shouldStoreOnlyTokenHash() {

        List<AnonymousParticipant> participants =
                participantRepository.findByMeetingId(
                        meeting.getId());

        AnonymousParticipant participant =
                participants.get(0);

        String savedHash = participant.getTokenHash();

        String expectedHash = tokenService.hashToken(token);

        assertEquals(expectedHash, savedHash);
        assertNotEquals(token, savedHash);
        assertEquals(64, savedHash.length());
    }

    // Test 6 - poprawne uwierzytelnienie
    @Test
    void shouldAuthenticateParticipant() {

        meetingService.changeStatus(
                meeting.getId(), hostId, MeetingStatus.CHAT);

        int anonymousId =
                participantService.authenticateParticipant(
                        meeting.getId(), token);

        AnonymousParticipant participant =
                participantRepository.findByMeetingId(
                        meeting.getId()).get(0);

        assertEquals(participant.getAnonymousId(), anonymousId);
    }

    // Test 7 - nieprawidlowy format tokenu
    @Test
    void shouldRejectInvalidTokenFormat() {

        meetingService.changeStatus(
                meeting.getId(), hostId, MeetingStatus.CHAT);

        assertThrows(SecurityException.class, () -> {
            participantService.authenticateParticipant(
                    meeting.getId(), "niepoprawny_token");
        });

        assertThrows(SecurityException.class, () -> {
            participantService.authenticateParticipant(
                    meeting.getId(), null);
        });
    }

    // Test 8 - token nieistniejacy w bazie
    @Test
    void shouldRejectUnknownToken() {

        meetingService.changeStatus(
                meeting.getId(), hostId, MeetingStatus.CHAT);

        String wrongToken = tokenService.generateToken();

        assertThrows(SecurityException.class, () -> {
            participantService.authenticateParticipant(
                    meeting.getId(), wrongToken);
        });
    }

    // Test 9 - token z innego spotkania
    @Test
    void shouldRejectTokenFromAnotherMeeting() {

        Meeting otherMeeting = meetingService.createMeeting(
                "Drugie spotkanie", hostId);

        String otherToken =
                participantService.createParticipant(
                        otherMeeting.getId());

        meetingService.changeStatus(
                meeting.getId(), hostId, MeetingStatus.CHAT);

        meetingService.changeStatus(
                otherMeeting.getId(), hostId, MeetingStatus.CHAT);

        assertThrows(SecurityException.class, () -> {
            participantService.authenticateParticipant(
                    otherMeeting.getId(), token);
        });

        assertThrows(SecurityException.class, () -> {
            participantService.authenticateParticipant(
                    meeting.getId(), otherToken);
        });
    }

    // Test 10 - uwierzytelnienie podczas rejestracji
    @Test
    void shouldRejectAuthenticationDuringRegistration() {

        assertThrows(SecurityException.class, () -> {
            participantService.authenticateParticipant(
                    meeting.getId(), token);
        });
    }

    // Test 11 - uwierzytelnienie podczas ankiety
    @Test
    void shouldAuthenticateDuringSurvey() {

        meetingService.changeStatus(
                meeting.getId(), hostId, MeetingStatus.CHAT);

        meetingService.changeStatus(
                meeting.getId(), hostId, MeetingStatus.SURVEY);

        int anonymousId =
                participantService.authenticateParticipant(
                        meeting.getId(), token);

        int expectedId = participantRepository.findByMeetingId(
                meeting.getId()).get(0).getAnonymousId();

        assertEquals(expectedId, anonymousId);
    }

    // Test 12 - uwierzytelnienie po zakonczeniu spotkania
    @Test
    void shouldRejectAuthenticationAfterMeetingFinished() {

        UUID id = meeting.getId();

        meetingService.changeStatus(
                id, hostId, MeetingStatus.CHAT);

        meetingService.changeStatus(
                id, hostId, MeetingStatus.SURVEY);

        meetingService.changeStatus(
                id, hostId, MeetingStatus.FINISHED);

        assertThrows(SecurityException.class, () -> {
            participantService.authenticateParticipant(
                    id, token);
        });
    }

    // Test 13 - zablokowany uczestnik
    @Test
    void shouldRejectBlockedParticipant() {

        meetingService.changeStatus(
                meeting.getId(), hostId, MeetingStatus.CHAT);

        int anonymousId =
                participantService.authenticateParticipant(
                        meeting.getId(), token);

        participantService.blockParticipant(
                meeting.getId(), anonymousId);

        assertThrows(SecurityException.class, () -> {
            participantService.authenticateParticipant(
                    meeting.getId(), token);
        });
    }

    // Test 14 - dodanie uczestnika po rozpoczeciu czatu
    @Test
    void shouldPreventCreatingParticipantAfterChatStarted() {

        meetingService.changeStatus(
                meeting.getId(), hostId, MeetingStatus.CHAT);

        assertThrows(IllegalStateException.class, () -> {
            participantService.createParticipant(
                    meeting.getId());
        });

        List<AnonymousParticipant> participants =
                participantRepository.findByMeetingId(
                        meeting.getId());

        assertEquals(1, participants.size());
    }
}