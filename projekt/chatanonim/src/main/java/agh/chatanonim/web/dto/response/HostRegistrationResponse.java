package agh.chatanonim.web.dto.response;

import agh.chatanonim.model.Registration;
import agh.chatanonim.model.RegistrationStatus;

import java.util.Objects;
import java.util.UUID;

// Szczegoly zgloszenia dla prowadzacego
public record HostRegistrationResponse(

        UUID id,
        UUID meetingId,
        String email,
        RegistrationStatus status

) {

    public static HostRegistrationResponse from(
            Registration registration) {

        Objects.requireNonNull(registration);

        return new HostRegistrationResponse(
                registration.getId(),
                registration.getMeetingId(),
                registration.getEmail(),
                registration.getStatus()
        );
    }
}