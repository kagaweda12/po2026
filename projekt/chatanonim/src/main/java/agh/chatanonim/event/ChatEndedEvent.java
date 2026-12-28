package agh.chatanonim.event;

import java.util.Objects;
import java.util.UUID;

// Zdarzenie zakonczenia czatu
public record ChatEndedEvent(UUID meetingId) {

    public ChatEndedEvent {

        Objects.requireNonNull(meetingId);
    }
}