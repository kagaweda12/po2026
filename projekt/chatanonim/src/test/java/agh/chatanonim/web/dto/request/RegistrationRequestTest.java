package agh.chatanonim.web.dto.request;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class RegistrationRequestTest {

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
    void shouldAcceptStudentEmail() {

        RegistrationRequest request =
                new RegistrationRequest(
                        "student@student.agh.edu.pl"
                );

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    void shouldAcceptAghEmail() {

        RegistrationRequest request =
                new RegistrationRequest(
                        "student@agh.edu.pl"
                );

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    void shouldRejectNullEmail() {

        RegistrationRequest request =
                new RegistrationRequest(null);

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void shouldRejectEmptyEmail() {

        RegistrationRequest request =
                new RegistrationRequest("");

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void shouldRejectBlankEmail() {

        RegistrationRequest request =
                new RegistrationRequest("    ");

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void shouldRejectInvalidEmailFormat() {

        RegistrationRequest request =
                new RegistrationRequest("student.agh.edu.pl");

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void shouldRejectEmailWithoutUsername() {

        RegistrationRequest request =
                new RegistrationRequest("@agh.edu.pl");

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void shouldRejectEmailWithTwoAtSigns() {

        RegistrationRequest request =
                new RegistrationRequest(
                        "student@@agh.edu.pl"
                );

        assertFalse(validator.validate(request).isEmpty());
    }
}