package agh.chatanonim.web.dto.response;

import agh.chatanonim.model.Registration;
import agh.chatanonim.model.RegistrationStatus;

import java.util.Objects;
import java.util.UUID;

// Potwierdzenie rejestracji dla uczestnika
public record RegistrationResponse(

        UUID meetingId,
        RegistrationStatus status

) {

    public static RegistrationResponse from(
            Registration registration) {

        Objects.requireNonNull(registration);

        return new RegistrationResponse(
                registration.getMeetingId(),
                registration.getStatus()
        );
    }
}