package agh.chatanonim.web.dto.response;

import agh.chatanonim.model.Registration;
import agh.chatanonim.model.RegistrationStatus;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class HostRegistrationResponseTest {

    @Test
    void shouldConvertRegistrationForHost() {

        UUID meetingId = UUID.randomUUID();

        Registration registration = new Registration(
                meetingId,
                "student@student.agh.edu.pl"
        );

        HostRegistrationResponse response =
                HostRegistrationResponse.from(registration);

        assertEquals(registration.getId(), response.id());
        assertEquals(meetingId, response.meetingId());

        assertEquals(
                "student@student.agh.edu.pl",
                response.email()
        );

        assertEquals(
                RegistrationStatus.PENDING,
                response.status()
        );
    }

    @Test
    void shouldPreserveAcceptedStatus() {

        Registration registration = new Registration(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "student@agh.edu.pl",
                RegistrationStatus.ACCEPTED
        );

        HostRegistrationResponse response =
                HostRegistrationResponse.from(registration);

        assertEquals(
                RegistrationStatus.ACCEPTED,
                response.status()
        );
    }

    @Test
    void shouldPreserveRejectedStatus() {

        Registration registration = new Registration(
                UUID.randomUUID(),
                UUID.randomUUID(),
                "student@agh.edu.pl",
                RegistrationStatus.REJECTED
        );

        HostRegistrationResponse response =
                HostRegistrationResponse.from(registration);

        assertEquals(
                RegistrationStatus.REJECTED,
                response.status()
        );
    }

    @Test
    void shouldRejectNullRegistration() {

        assertThrows(
                NullPointerException.class,
                () -> HostRegistrationResponse.from(null)
        );
    }
}