package agh.chatanonim.service;

import agh.chatanonim.config.ChatProperties;
import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;
import agh.chatanonim.model.Message;
import agh.chatanonim.repository.MeetingRepository;
import agh.chatanonim.repository.MessageRepository;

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
}