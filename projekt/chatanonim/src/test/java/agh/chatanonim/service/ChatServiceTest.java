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
import org.springframework.jdbc.core.JdbcTemplate;
import java.util.List;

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

    @Autowired
    private JdbcTemplate jdbcTemplate;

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
    @Test
    void shouldReturnMessagesForParticipant() {

        chatService.sendQuestion(
                meeting.getId(), token, "Pytanie 1"
        );

        chatService.sendQuestion(
                meeting.getId(), token, "Pytanie 2"
        );

        List<Message> messages = chatService
                .getMessagesForParticipant(
                        meeting.getId(), token
                );

        assertEquals(2, messages.size());

        for (Message message : messages) {

            assertEquals(meeting.getId(),
                    message.getMeetingId());

            assertEquals(anonymousId,
                    message.getAuthorId());
        }
    }
    @Test
    void shouldReturnMessagesForHost() {

        Message question = chatService.sendQuestion(
                meeting.getId(), token, "Testowe pytanie"
        );

        List<Message> messages = chatService
                .getMessagesForHost(
                        meeting.getId(), hostId
                );

        assertEquals(1, messages.size());

        assertEquals(question.getId(),
                messages.getFirst().getId());

        assertEquals("Testowe pytanie",
                messages.getFirst().getText());

        assertEquals(anonymousId,
                messages.getFirst().getAuthorId());
    }
    @Test
    void shouldReturnEmptyChatHistory() {

        List<Message> participantMessages = chatService
                .getMessagesForParticipant(
                        meeting.getId(), token
                );

        List<Message> hostMessages = chatService
                .getMessagesForHost(
                        meeting.getId(), hostId
                );

        assertTrue(participantMessages.isEmpty());
        assertTrue(hostMessages.isEmpty());
    }
    @Test
    void shouldRejectHistoryAccessForAnotherHost() {

        UUID anotherHostId = UUID.randomUUID();

        assertThrows(SecurityException.class, () ->
                chatService.getMessagesForHost(
                        meeting.getId(), anotherHostId
                )
        );
    }
    @Test
    void shouldRejectHistoryAccessForBlockedParticipant() {

        participantService.blockParticipant(
                meeting.getId(), anonymousId, hostId
        );

        assertThrows(SecurityException.class, () ->
                chatService.getMessagesForParticipant(
                        meeting.getId(), token
                )
        );
    }
    @Test
    void shouldRejectHistoryAccessWithInvalidToken() {

        assertThrows(SecurityException.class, () ->
                chatService.getMessagesForParticipant(
                        meeting.getId(),
                        "niepoprawny-token"
                )
        );
    }
    @Test
    void shouldReturnMessagesOnlyFromSelectedMeeting() {

        // Utworzenie drugiego spotkania
        Meeting secondMeeting = meetingService.createMeeting(
                "Drugie spotkanie", hostId
        );

        String secondToken = participantService.createParticipant(
                secondMeeting.getId()
        );

        meetingRepository.updateStatus(
                secondMeeting.getId(), MeetingStatus.CHAT
        );

        // Wiadomosc w pierwszym spotkaniu
        Message firstMessage = chatService.sendQuestion(
                meeting.getId(),
                token,
                "Pierwsze spotkanie"
        );

        // Wiadomosc w drugim spotkaniu
        Message secondMessage = chatService.sendQuestion(
                secondMeeting.getId(),
                secondToken,
                "Drugie spotkanie"
        );

        // Pobranie historii obu spotkan
        List<Message> firstHistory = chatService
                .getMessagesForParticipant(
                        meeting.getId(), token
                );

        List<Message> secondHistory = chatService
                .getMessagesForParticipant(
                        secondMeeting.getId(), secondToken
                );

        // Sprawdzenie izolacji wiadomosci
        assertEquals(1, firstHistory.size());
        assertEquals(1, secondHistory.size());

        assertEquals(firstMessage.getId(),
                firstHistory.getFirst().getId());

        assertEquals(secondMessage.getId(),
                secondHistory.getFirst().getId());
    }
    @Test
    void shouldAllowParticipantsToReadEachOthersMessages() {

        Meeting newMeeting = meetingService.createMeeting(
                "Wspolny czat", hostId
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

        // Wyslanie wiadomosci przez obu uczestnikow
        Message firstMessage = chatService.sendQuestion(
                newMeeting.getId(),
                firstToken,
                "Pytanie pierwszego uczestnika"
        );

        Message secondMessage = chatService.sendQuestion(
                newMeeting.getId(),
                secondToken,
                "Pytanie drugiego uczestnika"
        );

        // Pobranie historii przez obu uczestnikow
        List<Message> firstHistory = chatService
                .getMessagesForParticipant(
                        newMeeting.getId(), firstToken
                );

        List<Message> secondHistory = chatService
                .getMessagesForParticipant(
                        newMeeting.getId(), secondToken
                );

        assertEquals(2, firstHistory.size());
        assertEquals(2, secondHistory.size());

        // Pierwszy uczestnik widzi pytanie drugiego
        assertTrue(firstHistory.stream()
                .anyMatch(m -> m.getId()
                        .equals(secondMessage.getId())));

        // Drugi uczestnik widzi pytanie pierwszego
        assertTrue(secondHistory.stream()
                .anyMatch(m -> m.getId()
                        .equals(firstMessage.getId())));
    }
    @Test
    void shouldRejectHistoryAccessDuringSurvey() {

        chatService.sendQuestion(
                meeting.getId(), token, "Testowe pytanie"
        );

        meetingRepository.updateStatus(
                meeting.getId(), MeetingStatus.SURVEY
        );

        // Proba odczytu przez uczestnika
        assertThrows(IllegalStateException.class, () ->
                chatService.getMessagesForParticipant(
                        meeting.getId(), token
                )
        );

        // Proba odczytu przez prowadzacego
        assertThrows(IllegalStateException.class, () ->
                chatService.getMessagesForHost(
                        meeting.getId(), hostId
                )
        );
    }
    @Test
    void shouldReturnMessagesInChronologicalOrder() {

        // Najpierw zapisujemy nowsza wiadomosc
        chatService.sendQuestion(
                meeting.getId(),
                token,
                "Nowsza wiadomosc"
        );

        // Nastepnie zapisujemy starsza wiadomosc
        jdbcTemplate.update("""
            INSERT INTO session.message
            (id, meeting_id, author_id, text, created_at)
            VALUES (?, ?, ?, ?,
                    CURRENT_TIMESTAMP - INTERVAL '30 seconds')
            """,
                UUID.randomUUID(),
                meeting.getId(),
                anonymousId,
                "Starsza wiadomosc"
        );

        // Pobranie historii
        List<Message> messages = chatService
                .getMessagesForParticipant(
                        meeting.getId(), token
                );

        assertEquals(2, messages.size());

        assertEquals("Starsza wiadomosc",
                messages.getFirst().getText());

        assertEquals("Nowsza wiadomosc",
                messages.get(1).getText());
    }
    @Test
    void shouldSendHostMessageSuccessfully() {

        Message message = chatService.sendHostMessage(
                meeting.getId(),
                hostId,
                "Witam wszystkich na spotkaniu"
        );

        assertNotNull(message.getId());
        assertEquals(meeting.getId(), message.getMeetingId());

        assertNull(message.getAuthorId());
        assertNull(message.getReplyToId());

        assertTrue(message.isHostMessage());

        assertEquals("Witam wszystkich na spotkaniu",
                message.getText());
    }
    @Test
    void shouldSaveHostMessageInDatabase() {

        Message message = chatService.sendHostMessage(
                meeting.getId(),
                hostId,
                "Rozpoczynamy zajecia"
        );

        Message savedMessage = messageRepository
                .findById(message.getId())
                .orElseThrow();

        assertEquals(message.getId(), savedMessage.getId());

        assertNull(savedMessage.getAuthorId());
        assertNull(savedMessage.getReplyToId());

        assertTrue(savedMessage.isHostMessage());

        assertEquals("Rozpoczynamy zajecia",
                savedMessage.getText());
    }
    @Test
    void shouldRejectMessageFromAnotherHost() {

        UUID anotherHostId = UUID.randomUUID();

        assertThrows(SecurityException.class, () ->
                chatService.sendHostMessage(
                        meeting.getId(),
                        anotherHostId,
                        "Nieautoryzowana wiadomosc"
                )
        );

        assertTrue(messageRepository
                .findByMeetingIdOrderByCreatedAtAsc(
                        meeting.getId()
                ).isEmpty());
    }
    @Test
    void shouldRejectBlankHostMessage() {

        assertThrows(IllegalArgumentException.class, () ->
                chatService.sendHostMessage(
                        meeting.getId(),
                        hostId,
                        "    "
                )
        );
    }
    @Test
    void shouldRejectTooLongHostMessage() {

        String text = "a".repeat(2001);

        assertThrows(IllegalArgumentException.class, () ->
                chatService.sendHostMessage(
                        meeting.getId(),
                        hostId,
                        text
                )
        );
    }
    @Test
    void shouldAllowHostToSendMultipleMessages() {

        // Wyslanie 10 wiadomosci
        for (int i = 1; i <= 10; i++) {

            chatService.sendHostMessage(
                    meeting.getId(),
                    hostId,
                    "Wiadomosc numer " + i
            );
        }

        List<Message> messages = messageRepository
                .findByMeetingIdOrderByCreatedAtAsc(
                        meeting.getId()
                );

        assertEquals(10, messages.size());

        for (Message message : messages) {
            assertTrue(message.isHostMessage());
        }
    }
    @Test
    void shouldRejectHostMessageDuringSurvey() {

        meetingRepository.updateStatus(
                meeting.getId(), MeetingStatus.SURVEY
        );

        assertThrows(IllegalStateException.class, () ->
                chatService.sendHostMessage(
                        meeting.getId(),
                        hostId,
                        "Wiadomosc podczas ankiety"
                )
        );
    }
    @Test
    void shouldReplyToParticipantQuestion() {

        // Pytanie uczestnika
        Message question = chatService.sendQuestion(
                meeting.getId(),
                token,
                "Kiedy odbedzie sie kolokwium?"
        );

        // Odpowiedz prowadzacego
        Message reply = chatService.replyToQuestion(
                meeting.getId(),
                hostId,
                question.getId(),
                "Kolokwium odbedzie sie w poniedzialek"
        );

        assertNotNull(reply.getId());

        assertEquals(meeting.getId(),
                reply.getMeetingId());

        assertEquals(question.getId(),
                reply.getReplyToId());

        assertNull(reply.getAuthorId());
        assertTrue(reply.isHostMessage());

        assertEquals("Kolokwium odbedzie sie w poniedzialek",
                reply.getText());
    }
    @Test
    void shouldSaveReplyWithCorrectQuestionId() {

        Message question = chatService.sendQuestion(
                meeting.getId(),
                token,
                "Czy beda konsultacje?"
        );

        Message reply = chatService.replyToQuestion(
                meeting.getId(),
                hostId,
                question.getId(),
                "Tak, w piatek"
        );

        Message savedReply = messageRepository
                .findById(reply.getId())
                .orElseThrow();

        assertEquals(question.getId(),
                savedReply.getReplyToId());

        assertNull(savedReply.getAuthorId());

        assertTrue(savedReply.isHostMessage());

        assertEquals("Tak, w piatek",
                savedReply.getText());
    }
    @Test
    void shouldAllowMultipleRepliesToOneQuestion() {

        Message question = chatService.sendQuestion(
                meeting.getId(),
                token,
                "Gdzie odbeda sie zajecia?"
        );

        Message firstReply = chatService.replyToQuestion(
                meeting.getId(),
                hostId,
                question.getId(),
                "W budynku B1"
        );

        Message secondReply = chatService.replyToQuestion(
                meeting.getId(),
                hostId,
                question.getId(),
                "Dokladnie w sali 201"
        );

        assertEquals(question.getId(),
                firstReply.getReplyToId());

        assertEquals(question.getId(),
                secondReply.getReplyToId());

        assertNotEquals(firstReply.getId(),
                secondReply.getId());

        assertEquals(3, messageRepository
                .findByMeetingIdOrderByCreatedAtAsc(
                        meeting.getId()
                ).size());
    }
    @Test
    void shouldRejectReplyToNonExistingQuestion() {

        UUID nonExistingQuestionId = UUID.randomUUID();

        assertThrows(IllegalArgumentException.class, () ->
                chatService.replyToQuestion(
                        meeting.getId(),
                        hostId,
                        nonExistingQuestionId,
                        "Odpowiedz na nieistniejace pytanie"
                )
        );

        assertTrue(messageRepository
                .findByMeetingIdOrderByCreatedAtAsc(
                        meeting.getId()
                ).isEmpty());
    }
    @Test
    void shouldRejectReplyToQuestionFromAnotherMeeting() {

        // Utworzenie drugiego spotkania
        Meeting secondMeeting = meetingService.createMeeting(
                "Drugie spotkanie", hostId
        );

        String secondToken = participantService.createParticipant(
                secondMeeting.getId()
        );

        meetingRepository.updateStatus(
                secondMeeting.getId(), MeetingStatus.CHAT
        );

        // Pytanie uczestnika drugiego spotkania
        Message question = chatService.sendQuestion(
                secondMeeting.getId(),
                secondToken,
                "Pytanie z drugiego spotkania"
        );

        // Proba odpowiedzi w pierwszym spotkaniu
        assertThrows(IllegalArgumentException.class, () ->
                chatService.replyToQuestion(
                        meeting.getId(),
                        hostId,
                        question.getId(),
                        "Nieprawidlowa odpowiedz"
                )
        );

        assertTrue(messageRepository
                .findByMeetingIdOrderByCreatedAtAsc(
                        meeting.getId()
                ).isEmpty());

        assertEquals(1, messageRepository
                .findByMeetingIdOrderByCreatedAtAsc(
                        secondMeeting.getId()
                ).size());
    }
    @Test
    void shouldRejectReplyToHostMessage() {

        Message hostMessage = chatService.sendHostMessage(
                meeting.getId(),
                hostId,
                "Witam wszystkich"
        );

        assertThrows(IllegalArgumentException.class, () ->
                chatService.replyToQuestion(
                        meeting.getId(),
                        hostId,
                        hostMessage.getId(),
                        "Odpowiedz na wlasna wiadomosc"
                )
        );

        assertEquals(1, messageRepository
                .findByMeetingIdOrderByCreatedAtAsc(
                        meeting.getId()
                ).size());
    }
    @Test
    void shouldRejectReplyFromAnotherHost() {

        Message question = chatService.sendQuestion(
                meeting.getId(),
                token,
                "Pytanie uczestnika"
        );

        UUID anotherHostId = UUID.randomUUID();

        assertThrows(SecurityException.class, () ->
                chatService.replyToQuestion(
                        meeting.getId(),
                        anotherHostId,
                        question.getId(),
                        "Nieautoryzowana odpowiedz"
                )
        );

        assertEquals(1, messageRepository
                .findByMeetingIdOrderByCreatedAtAsc(
                        meeting.getId()
                ).size());
    }
    @Test
    void shouldRejectReplyAfterChatEnded() {

        Message question = chatService.sendQuestion(
                meeting.getId(),
                token,
                "Pytanie przed zakonczeniem czatu"
        );

        // Zakonczenie czatu
        meetingRepository.updateStatus(
                meeting.getId(), MeetingStatus.SURVEY
        );

        assertThrows(IllegalStateException.class, () ->
                chatService.replyToQuestion(
                        meeting.getId(),
                        hostId,
                        question.getId(),
                        "Spozniona odpowiedz"
                )
        );

        assertEquals(1, messageRepository
                .findByMeetingIdOrderByCreatedAtAsc(
                        meeting.getId()
                ).size());
    }
    @Test
    void shouldRejectMissingQuestionId() {

        assertThrows(IllegalArgumentException.class, () ->
                chatService.replyToQuestion(
                        meeting.getId(),
                        hostId,
                        null,
                        "Odpowiedz bez pytania"
                )
        );
    }
    @Test
    void shouldRejectReplyToAnotherReply() {

        Message question = chatService.sendQuestion(
                meeting.getId(),
                token,
                "Kiedy odbeda sie zajecia?"
        );

        Message reply = chatService.replyToQuestion(
                meeting.getId(),
                hostId,
                question.getId(),
                "W poniedzialek"
        );

        assertThrows(IllegalArgumentException.class, () ->
                chatService.replyToQuestion(
                        meeting.getId(),
                        hostId,
                        reply.getId(),
                        "Odpowiedz na odpowiedz"
                )
        );

        assertEquals(2, messageRepository
                .findByMeetingIdOrderByCreatedAtAsc(
                        meeting.getId()
                ).size());
    }
    @Test
    void shouldShowHostReplyInParticipantHistory() {

        Message question = chatService.sendQuestion(
                meeting.getId(),
                token,
                "Czy mozna korzystac z kalkulatora?"
        );

        Message reply = chatService.replyToQuestion(
                meeting.getId(),
                hostId,
                question.getId(),
                "Tak, mozna"
        );

        // Pobranie historii przez uczestnika
        List<Message> history = chatService
                .getMessagesForParticipant(
                        meeting.getId(), token
                );

        assertEquals(2, history.size());

        // Wyszukanie odpowiedzi prowadzacego
        Message savedReply = history.stream()
                .filter(m -> m.getId().equals(reply.getId()))
                .findFirst()
                .orElseThrow();

        assertTrue(savedReply.isHostMessage());

        assertNull(savedReply.getAuthorId());

        assertEquals(question.getId(),
                savedReply.getReplyToId());

        assertEquals("Tak, mozna",
                savedReply.getText());
    }
    @Test
    void shouldEndChatSuccessfully() {

        meetingService.endChat(
                meeting.getId(), hostId
        );

        Meeting updatedMeeting = meetingRepository
                .findById(meeting.getId())
                .orElseThrow();

        assertEquals(
                MeetingStatus.SURVEY,
                updatedMeeting.getStatus()
        );
    }
    @Test
    void shouldRejectEndingChatByAnotherHost() {

        UUID anotherHostId = UUID.randomUUID();

        assertThrows(SecurityException.class, () ->
                meetingService.endChat(
                        meeting.getId(), anotherHostId
                )
        );

        // Status spotkania nie powinien sie zmienic
        Meeting updatedMeeting = meetingRepository
                .findById(meeting.getId())
                .orElseThrow();

        assertEquals(
                MeetingStatus.CHAT,
                updatedMeeting.getStatus()
        );
    }
    @Test
    void shouldNotAllowEndingChatTwice() {

        meetingService.endChat(
                meeting.getId(), hostId
        );

        assertThrows(IllegalStateException.class, () ->
                meetingService.endChat(
                        meeting.getId(), hostId
                )
        );
    }
    @Test
    void shouldPreventSendingQuestionsAfterEndingChat() {

        meetingService.endChat(
                meeting.getId(), hostId
        );

        assertThrows(IllegalStateException.class, () ->
                chatService.sendQuestion(
                        meeting.getId(),
                        token,
                        "Pytanie po zakonczeniu czatu"
                )
        );

        assertTrue(messageRepository
                .findByMeetingIdOrderByCreatedAtAsc(
                        meeting.getId()
                ).isEmpty());
    }
    @Test
    void shouldPreserveMessagesAfterEndingChat() {

        // Wyslanie pytania
        Message question = chatService.sendQuestion(
                meeting.getId(),
                token,
                "Kiedy odbeda sie konsultacje?"
        );

        // Odpowiedz prowadzacego
        Message reply = chatService.replyToQuestion(
                meeting.getId(),
                hostId,
                question.getId(),
                "W poniedzialek"
        );

        // Zakonczenie czatu
        meetingService.endChat(
                meeting.getId(), hostId
        );

        // Pobranie wiadomosci bezposrednio z repozytorium
        List<Message> messages = messageRepository
                .findByMeetingIdOrderByCreatedAtAsc(
                        meeting.getId()
                );

        assertEquals(2, messages.size());

        assertTrue(messages.stream()
                .anyMatch(m -> m.getId()
                        .equals(question.getId())));

        assertTrue(messages.stream()
                .anyMatch(m -> m.getId()
                        .equals(reply.getId())));
    }
    @Test
    void shouldAllowAuthenticationAfterEndingChat() {

        meetingService.endChat(
                meeting.getId(), hostId
        );

        int participantId = participantService
                .authenticateParticipant(
                        meeting.getId(), token
                );

        assertEquals(anonymousId, participantId);
    }
    @Test
    void shouldRejectEndingChatDuringRegistration() {

        Meeting newMeeting = meetingService.createMeeting(
                "Spotkanie podczas rejestracji", hostId
        );

        assertThrows(IllegalStateException.class, () ->
                meetingService.endChat(
                        newMeeting.getId(), hostId
                )
        );

        Meeting updatedMeeting = meetingRepository
                .findById(newMeeting.getId())
                .orElseThrow();

        assertEquals(
                MeetingStatus.REGISTRATION,
                updatedMeeting.getStatus()
        );
    }
    @Test
    void shouldRejectEndingNonExistingChat() {

        UUID nonExistingMeetingId = UUID.randomUUID();

        assertThrows(IllegalArgumentException.class, () ->
                meetingService.endChat(
                        nonExistingMeetingId, hostId
                )
        );
    }
    @Test
    void shouldRejectEndingChatWithMissingIdentifiers() {

        assertThrows(IllegalArgumentException.class, () ->
                meetingService.endChat(null, hostId)
        );

        assertThrows(IllegalArgumentException.class, () ->
                meetingService.endChat(meeting.getId(), null)
        );
    }
    @Test
    void shouldDisableChatHistoryAfterEndingChat() {

        chatService.sendQuestion(
                meeting.getId(), token, "Testowe pytanie"
        );

        meetingService.endChat(
                meeting.getId(), hostId
        );

        // Uczestnik nie moze pobrac historii
        assertThrows(IllegalStateException.class, () ->
                chatService.getMessagesForParticipant(
                        meeting.getId(), token
                )
        );

        // Prowadzacy nie moze pobrac historii czatu
        assertThrows(IllegalStateException.class, () ->
                chatService.getMessagesForHost(
                        meeting.getId(), hostId
                )
        );

        // Wiadomosc nadal istnieje w bazie
        assertEquals(1, messageRepository
                .findByMeetingIdOrderByCreatedAtAsc(
                        meeting.getId()
                ).size());
    }
    @Test
    void shouldKeepParticipantBlockedAfterEndingChat() {

        // Zablokowanie uczestnika
        participantService.blockParticipant(
                meeting.getId(), anonymousId, hostId
        );

        // Zakonczenie czatu
        meetingService.endChat(
                meeting.getId(), hostId
        );

        // Brak mozliwosci uwierzytelnienia do ankiety
        assertThrows(SecurityException.class, () ->
                participantService.authenticateParticipant(
                        meeting.getId(), token
                )
        );
    }

}