package agh.chatanonim.model;

import org.junit.jupiter.api.Test;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RegistrationTest {

    @Test
    void shouldCreateRegistration() {
        UUID meetingId = UUID.randomUUID();

        Registration registration = new Registration(
                meetingId,
                "student@student.agh.edu.pl"
        );

        assertNotNull(registration.getId());
        assertEquals(meetingId, registration.getMeetingId());
        assertEquals("student@student.agh.edu.pl",
                registration.getEmail());
        assertEquals(RegistrationStatus.PENDING,
                registration.getStatus());
    }

    @Test
    void shouldAcceptRegistration() {
        Registration registration = new Registration(
                UUID.randomUUID(),
                "student@student.agh.edu.pl"
        );

        registration.setStatus(RegistrationStatus.ACCEPTED);

        assertEquals(RegistrationStatus.ACCEPTED,
                registration.getStatus());
    }
}