package agh.chatanonim.web.dto.request;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CreateMeetingRequestTest {

    private static ValidatorFactory factory;
    private static Validator validator;

    @BeforeAll
    static void setUp() {

        factory = Validation.buildDefaultValidatorFactory();
        validator = factory.getValidator();
    }

    @AfterAll
    static void tearDown() {
        factory.close();
    }

    @Test
    void shouldAcceptValidMeetingName() {

        CreateMeetingRequest request =
                new CreateMeetingRequest("Wyklad 5");

        assertTrue(validator.validate(request).isEmpty());

        assertEquals("Wyklad 5", request.name());
    }

    @Test
    void shouldRejectNullName() {

        CreateMeetingRequest request =
                new CreateMeetingRequest(null);

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void shouldRejectEmptyName() {

        CreateMeetingRequest request =
                new CreateMeetingRequest("");

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void shouldRejectBlankName() {

        CreateMeetingRequest request =
                new CreateMeetingRequest("    ");

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void shouldRejectWhitespaceName() {

        CreateMeetingRequest request =
                new CreateMeetingRequest("\n\t  ");

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void shouldAcceptPolishCharacters() {

        CreateMeetingRequest request =
                new CreateMeetingRequest(
                        "Wykład - sieci komputerowe"
                );

        assertTrue(validator.validate(request).isEmpty());
    }
}