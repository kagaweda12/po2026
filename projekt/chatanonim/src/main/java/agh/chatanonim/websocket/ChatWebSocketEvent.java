package agh.chatanonim.websocket;

import agh.chatanonim.web.dto.response.MessageResponse;

import java.util.Objects;
import java.util.UUID;

// Zdarzenie przekazywane aplikacji klienckiej
public record ChatWebSocketEvent(

        EventType type,
        UUID meetingId,
        MessageResponse message

) {

    public ChatWebSocketEvent {

        Objects.requireNonNull(type);
        Objects.requireNonNull(meetingId);

        if (type == EventType.NEW_MESSAGE) {

            Objects.requireNonNull(message);

            if (!meetingId.equals(message.meetingId())) {

                throw new IllegalArgumentException(
                        "Wiadomosc nalezy do innego spotkania"
                );
            }

        } else if (message != null) {

            throw new IllegalArgumentException(
                    "Nieprawidlowa zawartosc zdarzenia"
            );
        }
    }

    // Rodzaje zdarzen WebSocket
    public enum EventType {

        NEW_MESSAGE,
        PARTICIPANT_BLOCKED,
        CHAT_ENDED
    }

    // Przygotowanie zdarzenia nowej wiadomosci
    public static ChatWebSocketEvent newMessage(
            MessageResponse message) {

        Objects.requireNonNull(message);

        return new ChatWebSocketEvent(
                EventType.NEW_MESSAGE,
                message.meetingId(),
                message
        );
    }
    // Przygotowanie powiadomienia o blokadzie
    public static ChatWebSocketEvent participantBlocked(
            UUID meetingId) {

        return new ChatWebSocketEvent(
                EventType.PARTICIPANT_BLOCKED,
                meetingId,
                null
        );
    }
    // Przygotowanie powiadomienia o zakonczeniu czatu
    public static ChatWebSocketEvent chatEnded(UUID meetingId) {

        return new ChatWebSocketEvent(
                EventType.CHAT_ENDED,
                meetingId,
                null
        );
    }
}