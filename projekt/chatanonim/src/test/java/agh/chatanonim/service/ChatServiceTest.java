package agh.chatanonim.service;

import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;
import agh.chatanonim.model.Message;
import agh.chatanonim.repository.MeetingRepository;
import agh.chatanonim.repository.MessageRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class ChatServiceTest {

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

    private Meeting meeting;
    private UUID hostId;
    private String token;
    private int anonymousId;

    // Przygotowanie spotkania i uczestnika
    @BeforeEach
    void setUp() {

        hostId = UUID.randomUUID();

        meeting = meetingService.createMeeting(
                "Testowe spotkanie", hostId
        );

        token = participantService.createParticipant(
                meeting.getId()
        );

        meetingRepository.updateStatus(
                meeting.getId(), MeetingStatus.CHAT
        );

        anonymousId = participantService
                .authenticateParticipant(
                        meeting.getId(), token
                );
    }
    @Test
    void shouldSendQuestionSuccessfully() {

        Message message = chatService.sendQuestion(
                meeting.getId(),
                token,
                "Kiedy odbedzie sie kolokwium?"
        );

        assertNotNull(message.getId());
        assertEquals(meeting.getId(), message.getMeetingId());
        assertEquals(anonymousId, message.getAuthorId());
        assertEquals("Kiedy odbedzie sie kolokwium?",
                message.getText());

        assertNull(message.getReplyToId());
        assertFalse(message.isHostMessage());
    }
    @Test
    void shouldSaveQuestionInDatabase() {

        Message message = chatService.sendQuestion(
                meeting.getId(),
                token,
                "Czy beda konsultacje?"
        );

        Message savedMessage = messageRepository
                .findById(message.getId())
                .orElseThrow();

        assertEquals(message.getId(), savedMessage.getId());
        assertEquals(meeting.getId(), savedMessage.getMeetingId());
        assertEquals(anonymousId, savedMessage.getAuthorId());
        assertEquals("Czy beda konsultacje?",
                savedMessage.getText());

        assertNull(savedMessage.getReplyToId());
    }
    @Test
    void shouldRemoveUnnecessarySpaces() {

        Message message = chatService.sendQuestion(
                meeting.getId(),
                token,
                "    Testowa wiadomosc    "
        );

        assertEquals("Testowa wiadomosc", message.getText());
    }
    @Test
    void shouldRejectNullMessage() {

        assertThrows(IllegalArgumentException.class, () ->
                chatService.sendQuestion(
                        meeting.getId(), token, null
                )
        );
    }
    @Test
    void shouldRejectEmptyMessage() {

        assertThrows(IllegalArgumentException.class, () ->
                chatService.sendQuestion(
                        meeting.getId(), token, ""
                )
        );
    }
    @Test
    void shouldRejectBlankMessage() {

        assertThrows(IllegalArgumentException.class, () ->
                chatService.sendQuestion(
                        meeting.getId(), token, "   \n\t  "
                )
        );
    }
    @Test
    void shouldAcceptMessageWithMaximumLength() {

        String text = "a".repeat(2000);

        Message message = chatService.sendQuestion(
                meeting.getId(), token, text
        );

        assertEquals(2000, message.getText().length());
        assertEquals(text, message.getText());
    }
    @Test
    void shouldRejectTooLongMessage() {

        String text = "a".repeat(2001);

        assertThrows(IllegalArgumentException.class, () ->
                chatService.sendQuestion(
                        meeting.getId(), token, text
                )
        );

        assertTrue(messageRepository
                .findByMeetingIdOrderByCreatedAtAsc(
                        meeting.getId()
                ).isEmpty());
    }
    @Test
    void shouldRejectInvalidToken() {

        assertThrows(SecurityException.class, () ->
                chatService.sendQuestion(
                        meeting.getId(),
                        "niepoprawny-token",
                        "Testowa wiadomosc"
                )
        );

        assertTrue(messageRepository
                .findByMeetingIdOrderByCreatedAtAsc(
                        meeting.getId()
                ).isEmpty());
    }
    @Test
    void shouldRejectBlockedParticipant() {

        participantService.blockParticipant(
                meeting.getId(), anonymousId, hostId
        );

        assertThrows(SecurityException.class, () ->
                chatService.sendQuestion(
                        meeting.getId(),
                        token,
                        "Proba wyslania wiadomosci"
                )
        );

        assertTrue(messageRepository
                .findByMeetingIdOrderByCreatedAtAsc(
                        meeting.getId()
                ).isEmpty());
    }
    @Test
    void shouldRejectQuestionDuringSurvey() {

        meetingRepository.updateStatus(
                meeting.getId(), MeetingStatus.SURVEY
        );

        assertThrows(IllegalStateException.class, () ->
                chatService.sendQuestion(
                        meeting.getId(),
                        token,
                        "Pytanie podczas ankiety"
                )
        );
    }
    @Test
    void shouldRejectQuestionAfterMeetingFinished() {

        meetingRepository.updateStatus(
                meeting.getId(), MeetingStatus.FINISHED
        );

        assertThrows(IllegalStateException.class, () ->
                chatService.sendQuestion(
                        meeting.getId(),
                        token,
                        "Pytanie po zakonczeniu spotkania"
                )
        );
    }
    @Test
    void shouldRejectTokenFromAnotherMeeting() {

        // Utworzenie drugiego spotkania
        Meeting secondMeeting = meetingService.createMeeting(
                "Drugie spotkanie", UUID.randomUUID()
        );

        // Utworzenie uczestnika drugiego spotkania
        String secondToken = participantService.createParticipant(
                secondMeeting.getId()
        );

        meetingRepository.updateStatus(
                secondMeeting.getId(), MeetingStatus.CHAT
        );

        // Proba uzycia tokenu z drugiego spotkania
        assertThrows(SecurityException.class, () ->
                chatService.sendQuestion(
                        meeting.getId(),
                        secondToken,
                        "Proba dostepu do innego spotkania"
                )
        );

        // Sprawdzenie czy wiadomosc nie zostala zapisana
        assertTrue(messageRepository
                .findByMeetingIdOrderByCreatedAtAsc(
                        meeting.getId()
                ).isEmpty());
    }
    @Test
    void shouldAssignCorrectAuthorsToMessages() {

        // Utworzenie nowego spotkania
        Meeting newMeeting = meetingService.createMeeting(
                "Spotkanie dwoch uczestnikow", hostId
        );

        // Utworzenie dwoch uczestnikow
        String firstToken = participantService.createParticipant(
                newMeeting.getId()
        );

        String secondToken = participantService.createParticipant(
                newMeeting.getId()
        );

        meetingRepository.updateStatus(
                newMeeting.getId(), MeetingStatus.CHAT
        );

        // Pobranie anonimowych identyfikatorow
        int firstId = participantService.authenticateParticipant(
                newMeeting.getId(), firstToken
        );

        int secondId = participantService.authenticateParticipant(
                newMeeting.getId(), secondToken
        );

        // Wyslanie wiadomosci
        Message firstMessage = chatService.sendQuestion(
                newMeeting.getId(),
                firstToken,
                "Pierwsze pytanie"
        );

        Message secondMessage = chatService.sendQuestion(
                newMeeting.getId(),
                secondToken,
                "Drugie pytanie"
        );

        // Sprawdzenie poprawnosci autorow
        assertNotEquals(firstId, secondId);

        assertEquals(firstId, firstMessage.getAuthorId());
        assertEquals(secondId, secondMessage.getAuthorId());

        assertNotEquals(
                firstMessage.getAuthorId(),
                secondMessage.getAuthorId()
        );

        // Sprawdzenie liczby zapisanych wiadomosci
        assertEquals(2, messageRepository
                .findByMeetingIdOrderByCreatedAtAsc(
                        newMeeting.getId()
                ).size());
    }
    @Test
    void shouldRejectQuestionDuringRegistration() {

        Meeting newMeeting = meetingService.createMeeting(
                "Spotkanie w trakcie rejestracji", hostId
        );

        String newToken = participantService.createParticipant(
                newMeeting.getId()
        );

        assertThrows(IllegalStateException.class, () ->
                chatService.sendQuestion(
                        newMeeting.getId(),
                        newToken,
                        "Pytanie przed rozpoczeciem czatu"
                )
        );

        assertTrue(messageRepository
                .findByMeetingIdOrderByCreatedAtAsc(
                        newMeeting.getId()
                ).isEmpty());
    }
    @Test
    void shouldNeverTreatParticipantAsHost() {

        Message message = chatService.sendQuestion(
                meeting.getId(),
                token,
                "Prowadzacy: Kolokwium zostalo odwolane"
        );

        Message savedMessage = messageRepository
                .findById(message.getId())
                .orElseThrow();

        assertFalse(savedMessage.isHostMessage());

        assertNotNull(savedMessage.getAuthorId());

        assertEquals(
                anonymousId,
                savedMessage.getAuthorId()
        );

        assertNull(savedMessage.getReplyToId());
    }
    @Test
    void shouldRejectMissingToken() {

        assertThrows(SecurityException.class, () ->
                chatService.sendQuestion(
                        meeting.getId(),
                        null,
                        "Wiadomosc bez tokenu"
                )
        );

        assertTrue(messageRepository
                .findByMeetingIdOrderByCreatedAtAsc(
                        meeting.getId()
                ).isEmpty());
    }

}