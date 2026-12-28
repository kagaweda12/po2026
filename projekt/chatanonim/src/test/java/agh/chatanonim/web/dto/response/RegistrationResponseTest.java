package agh.chatanonim.web.dto.response;

import agh.chatanonim.model.Registration;
import agh.chatanonim.model.RegistrationStatus;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class RegistrationResponseTest {

    @Test
    void shouldConvertRegistration() {

        UUID meetingId = UUID.randomUUID();

        Registration registration = new Registration(
                meetingId,
                "student@student.agh.edu.pl"
        );

        RegistrationResponse response =
                RegistrationResponse.from(registration);

        assertEquals(meetingId, response.meetingId());

        assertEquals(
                RegistrationStatus.PENDING,
                response.status()
        );
    }

    @Test
    void shouldNotExposeEmail() {

        assertThrows(
                NoSuchMethodException.class,
                () -> RegistrationResponse.class
                        .getMethod("email")
        );
    }

    @Test
    void shouldNotExposeRegistrationId() {

        assertThrows(
                NoSuchMethodException.class,
                () -> RegistrationResponse.class
                        .getMethod("id")
        );
    }

    @Test
    void shouldContainOnlyAllowedFields() {

        var fields = Arrays.stream(
                        RegistrationResponse.class
                                .getRecordComponents()
                )
                .map(component -> component.getName())
                .toList();

        assertEquals(2, fields.size());
        assertTrue(fields.contains("meetingId"));
        assertTrue(fields.contains("status"));
    }

    @Test
    void shouldRejectNullRegistration() {

        assertThrows(
                NullPointerException.class,
                () -> RegistrationResponse.from(null)
        );
    }
}