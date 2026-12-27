package agh.chatanonim.web.dto.response;

import agh.chatanonim.model.Message;

import java.util.Objects;
import java.util.UUID;

// Wiadomosc zwracana aplikacji klienckiej
public record MessageResponse(

        UUID id,
        UUID meetingId,
        Integer authorId,
        UUID replyToId,
        String text,
        MessageType type

) {

    // Zamiana modelu na obiekt odpowiedzi API
    public static MessageResponse from(Message message) {

        Objects.requireNonNull(message);

        MessageType type;

        if (!message.isHostMessage()) {
            type = MessageType.QUESTION;
        } else if (message.getReplyToId() != null) {
            type = MessageType.HOST_REPLY;
        } else {
            type = MessageType.HOST_MESSAGE;
        }

        return new MessageResponse(
                message.getId(),
                message.getMeetingId(),
                message.getAuthorId(),
                message.getReplyToId(),
                message.getText(),
                type
        );
    }
}