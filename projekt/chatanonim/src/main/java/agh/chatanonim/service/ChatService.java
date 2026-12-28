package agh.chatanonim.service;

import agh.chatanonim.config.ChatProperties;
import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;
import agh.chatanonim.model.Message;
import agh.chatanonim.repository.MeetingRepository;
import agh.chatanonim.repository.MessageRepository;
import java.util.List;
import agh.chatanonim.event.MessageCreatedEvent;
import org.springframework.context.ApplicationEventPublisher;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class ChatService {

    private final MessageRepository messageRepository;
    private final MeetingRepository meetingRepository;
    private final AnonymousParticipantService participantService;
    private final ChatProperties chatProperties;
    private final AntiSpamService antiSpamService;
    private final ApplicationEventPublisher eventPublisher;

    // Konstruktor
    public ChatService(
            MessageRepository messageRepository,
            MeetingRepository meetingRepository,
            AnonymousParticipantService participantService,
            ChatProperties chatProperties,
            AntiSpamService antiSpamService,
            ApplicationEventPublisher eventPublisher) {

        this.messageRepository = messageRepository;
        this.meetingRepository = meetingRepository;
        this.participantService = participantService;
        this.chatProperties = chatProperties;
        this.antiSpamService = antiSpamService;
        this.eventPublisher = eventPublisher;
    }

    // Wysylanie pytania przez uczestnika
    @Transactional(noRollbackFor = SpamDetectedException.class)
    public Message sendQuestion(
            UUID meetingId,
            String token,
            String text) {

        // Sprawdzenie tresci wiadomosci
        String validText = validateMessageText(text);

        // Pobranie i zablokowanie spotkania
        Meeting meeting = meetingRepository
                .findByIdForUpdate(meetingId)
                .orElseThrow(() -> new SecurityException(
                        "Brak dostepu do spotkania"
                ));

        // Sprawdzenie czy czat jest aktywny
        validateChatStatus(meeting);

        // Weryfikacja tokenu i pobranie anonimowego ID
        int anonymousId = participantService
                .authenticateParticipant(meetingId, token);

        // Sprawdzenie limitu antyspamowego
        antiSpamService.checkMessageLimit(
                meetingId, anonymousId
        );

        // Utworzenie wiadomosci
        Message message = new Message(
                meetingId,
                anonymousId,
                null,
                validText
        );

        // Zapis i powiadomienie odbiorcow
        return saveAndPublish(message);
    }

    // Sprawdzenie poprawnosci tresci wiadomosci
    private String validateMessageText(String text) {

        if (text == null || text.isBlank()) {

            throw new IllegalArgumentException(
                    "Wiadomosc nie moze byc pusta"
            );
        }

        String correctText = text.strip();

        if (correctText.length()
                > chatProperties.getMaxMessageLength()) {

            throw new IllegalArgumentException(
                    "Przekroczono maksymalna dlugosc wiadomosci"
            );
        }

        return correctText;
    }
    // Pobranie aktywnego czatu z blokada wspoldzielona
    private Meeting getActiveChat(UUID meetingId) {

        Meeting meeting = meetingRepository
                .findByIdForShare(meetingId)
                .orElseThrow(() -> new SecurityException(
                        "Brak dostepu do spotkania"
                ));

        validateChatStatus(meeting);

        return meeting;
    }
    // Pobieranie historii czatu przez uczestnika
    @Transactional
    public List<Message> getMessagesForParticipant(
            UUID meetingId,
            String token) {

        // Sprawdzenie aktywnosci czatu
        getActiveChat(meetingId);

        // Sprawdzenie tokenu i blokady uczestnika
        participantService.authenticateParticipant(
                meetingId, token
        );

        // Pobranie wiadomosci w kolejnosci chronologicznej
        return messageRepository
                .findByMeetingIdOrderByCreatedAtAsc(
                        meetingId
                );
    }
    // Pobieranie historii czatu przez prowadzacego
    @Transactional
    public List<Message> getMessagesForHost(
            UUID meetingId,
            UUID hostId) {

        // Pobranie spotkania z blokada wspoldzielona
        Meeting meeting = meetingRepository
                .findByIdForShare(meetingId)
                .orElseThrow(() -> new SecurityException(
                        "Brak dostepu do spotkania"
                ));

        // Sprawdzenie wlasciciela spotkania
        validateHost(meeting, hostId);

        // Sprawdzenie aktywnosci czatu
        validateChatStatus(meeting);

        // Pobranie historii w kolejnosci chronologicznej
        return messageRepository
                .findByMeetingIdOrderByCreatedAtAsc(
                        meetingId
                );
    }
    // Sprawdzenie mozliwosci wyslania wiadomosci
// przez prowadzacego
    private void validateHostForSending(
            UUID meetingId, UUID hostId) {

        Meeting meeting = meetingRepository
                .findByIdForUpdate(meetingId)
                .orElseThrow(() -> new SecurityException(
                        "Brak dostepu do spotkania"
                ));

        validateHost(meeting, hostId);

        validateChatStatus(meeting);
    }
    // Wysylanie samodzielnej wiadomosci prowadzacego
    @Transactional
    public Message sendHostMessage(
            UUID meetingId,
            UUID hostId,
            String text) {

        // Sprawdzenie tresci wiadomosci
        String validText = validateMessageText(text);

        // Sprawdzenie uprawnien i statusu czatu
        validateHostForSending(meetingId, hostId);

        // Utworzenie wiadomosci prowadzacego
        Message message = new Message(
                meetingId,
                null,
                null,
                validText
        );

        // Zapis i powiadomienie odbiorcow
        return saveAndPublish(message);
    }
    // Odpowiadanie prowadzacego na pytanie uczestnika
    @Transactional
    public Message replyToQuestion(
            UUID meetingId,
            UUID hostId,
            UUID questionId,
            String text) {

        // Sprawdzenie tresci odpowiedzi
        String validText = validateMessageText(text);

        // Sprawdzenie uprawnien prowadzacego
        validateHostForSending(meetingId, hostId);

        // Sprawdzenie identyfikatora pytania
        if (questionId == null) {

            throw new IllegalArgumentException(
                    "Brak identyfikatora pytania"
            );
        }

        // Pobranie pytania z bazy danych
        Message question = messageRepository
                .findById(questionId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Pytanie nie istnieje w tym spotkaniu"
                ));

        // Sprawdzenie czy pytanie nalezy do tego spotkania
        if (!question.getMeetingId().equals(meetingId)) {

            throw new IllegalArgumentException(
                    "Pytanie nie istnieje w tym spotkaniu"
            );
        }

        // Prowadzacy odpowiada tylko na pytania uczestnikow
        if (question.isHostMessage()) {

            throw new IllegalArgumentException(
                    "Mozna odpowiadac tylko na pytania uczestnikow"
            );
        }

        // Utworzenie odpowiedzi prowadzacego
        Message reply = new Message(
                meetingId,
                null,
                questionId,
                validText
        );

        // Zapis i powiadomienie odbiorcow
        return saveAndPublish(reply);
    }
    // Sprawdzenie czy czat jest aktywny
    private void validateChatStatus(Meeting meeting) {

        if (meeting.getStatus() != MeetingStatus.CHAT) {

            throw new IllegalStateException(
                    "Czat nie jest aktywny"
            );
        }
    }
    // Sprawdzenie uprawnien prowadzacego
    private void validateHost(Meeting meeting, UUID hostId) {

        if (!meeting.getHostId().equals(hostId)) {

            throw new SecurityException(
                    "Brak uprawnien do tego spotkania"
            );
        }
    }
    // Zapis wiadomosci i opublikowanie zdarzenia
    private Message saveAndPublish(Message message) {

        messageRepository.save(message);

        eventPublisher.publishEvent(
                new MessageCreatedEvent(message)
        );

        return message;
    }
}