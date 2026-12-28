package agh.chatanonim.event;

import java.util.Objects;
import java.util.UUID;

// Zdarzenie zablokowania anonimowego uczestnika
public record ParticipantBlockedEvent(

        UUID meetingId,
        int anonymousId

) {

    public ParticipantBlockedEvent {

        Objects.requireNonNull(meetingId);

        if (anonymousId <= 0) {

            throw new IllegalArgumentException(
                    "Nieprawidlowy identyfikator uczestnika"
            );
        }
    }
}