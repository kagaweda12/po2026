package agh.chatanonim.web.dto.response;

import java.util.Objects;
import java.util.UUID;

// Dane anonimowego uczestnika zwracane klientowi
public record ParticipantResponse(

        UUID meetingId,
        int anonymousId

) {

    // Sprawdzenie poprawnosci danych
    public ParticipantResponse {

        Objects.requireNonNull(meetingId);

        if (anonymousId < 1000 || anonymousId > 9999) {
            throw new IllegalArgumentException(
                    "Nieprawidlowy numer uczestnika"
            );
        }
    }
}