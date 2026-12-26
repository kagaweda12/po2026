package agh.chatanonim.service;

import agh.chatanonim.config.ChatProperties;
import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;
import agh.chatanonim.model.Message;
import agh.chatanonim.repository.MeetingRepository;
import agh.chatanonim.repository.MessageRepository;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
public class ChatService {

    private final MessageRepository messageRepository;
    private final MeetingRepository meetingRepository;
    private final AnonymousParticipantService participantService;
    private final ChatProperties chatProperties;

    // Konstruktor
    public ChatService(
            MessageRepository messageRepository,
            MeetingRepository meetingRepository,
            AnonymousParticipantService participantService,
            ChatProperties chatProperties) {

        this.messageRepository = messageRepository;
        this.meetingRepository = meetingRepository;
        this.participantService = participantService;
        this.chatProperties = chatProperties;
    }

    // Wysylanie pytania przez uczestnika
    @Transactional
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
        if (meeting.getStatus() != MeetingStatus.CHAT) {

            throw new IllegalStateException(
                    "Czat nie jest aktywny"
            );
        }

        // Weryfikacja tokenu i pobranie anonimowego ID
        int anonymousId = participantService
                .authenticateParticipant(meetingId, token);

        // Utworzenie wiadomosci
        Message message = new Message(
                meetingId,
                anonymousId,
                null,
                validText
        );

        // Zapis wiadomosci w bazie
        messageRepository.save(message);

        return message;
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
    // Pobranie spotkania i sprawdzenie aktywnosci czatu
    private Meeting getActiveChat(UUID meetingId) {

        Meeting meeting = meetingRepository
                .findById(meetingId)
                .orElseThrow(() -> new SecurityException(
                        "Brak dostepu do spotkania"
                ));

        if (meeting.getStatus() != MeetingStatus.CHAT) {

            throw new IllegalStateException(
                    "Czat nie jest aktywny"
            );
        }

        return meeting;
    }
    // Pobieranie historii czatu przez uczestnika
    @Transactional(readOnly = true)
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
    @Transactional(readOnly = true)
    public List<Message> getMessagesForHost(
            UUID meetingId,
            UUID hostId) {

        // Sprawdzenie aktywnosci czatu
        Meeting meeting = getActiveChat(meetingId);

        // Sprawdzenie uprawnien prowadzacego
        if (!meeting.getHostId().equals(hostId)) {

            throw new SecurityException(
                    "Brak uprawnien do tego spotkania"
            );
        }

        // Pobranie wszystkich wiadomosci spotkania
        return messageRepository
                .findByMeetingIdOrderByCreatedAtAsc(
                        meetingId
                );
    }
    // Sprawdzenie uprawnien prowadzacego i aktywnosci czatu
    private void validateHostForSending(
            UUID meetingId, UUID hostId) {

        // Zablokowanie rekordu spotkania
        Meeting meeting = meetingRepository
                .findByIdForUpdate(meetingId)
                .orElseThrow(() -> new SecurityException(
                        "Brak dostepu do spotkania"
                ));

        // Sprawdzenie wlasciciela spotkania
        if (!meeting.getHostId().equals(hostId)) {

            throw new SecurityException(
                    "Brak uprawnien do tego spotkania"
            );
        }

        // Sprawdzenie statusu spotkania
        if (meeting.getStatus() != MeetingStatus.CHAT) {

            throw new IllegalStateException(
                    "Czat nie jest aktywny"
            );
        }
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

        // Zapis w bazie danych
        messageRepository.save(message);

        return message;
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

        // Zapis odpowiedzi w bazie
        messageRepository.save(reply);

        return reply;
    }
}