package agh.chatanonim.service;

import agh.chatanonim.config.ChatProperties;
import agh.chatanonim.repository.MessageRepository;

import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
public class AntiSpamService {

    private final MessageRepository messageRepository;
    private final AnonymousParticipantService participantService;
    private final ChatProperties chatProperties;

    // Konstruktor
    public AntiSpamService(
            MessageRepository messageRepository,
            AnonymousParticipantService participantService,
            ChatProperties chatProperties) {

        this.messageRepository = messageRepository;
        this.participantService = participantService;
        this.chatProperties = chatProperties;
    }

    // Sprawdzenie limitu wiadomosci uczestnika
    void checkMessageLimit(UUID meetingId, int anonymousId) {

        // Pobranie liczby wiadomosci z okreslonego czasu
        int messageCount = messageRepository
                .countRecentMessagesByAuthor(
                        meetingId,
                        anonymousId,
                        chatProperties.getTimeWindowSeconds()
                );

        // Sprawdzenie przekroczenia limitu
        if (messageCount >= chatProperties.getMaxMessages()) {

            // Automatyczne zablokowanie uczestnika
            participantService.blockParticipantForSpam(
                    meetingId, anonymousId
            );

            // Poinformowanie o wykryciu spamu
            throw new SpamDetectedException(
                    "Przekroczono limit wiadomosci. "
                            + "Uczestnik zostal zablokowany."
            );
        }
    }
}