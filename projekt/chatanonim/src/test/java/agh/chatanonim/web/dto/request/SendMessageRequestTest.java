package agh.chatanonim.web.dto.request;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SendMessageRequestTest {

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
    void shouldAcceptValidMessage() {

        SendMessageRequest request =
                new SendMessageRequest("Przykladowe pytanie");

        assertTrue(validator.validate(request).isEmpty());

        assertEquals("Przykladowe pytanie", request.text());
    }

    @Test
    void shouldRejectNullMessage() {

        SendMessageRequest request =
                new SendMessageRequest(null);

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void shouldRejectEmptyMessage() {

        SendMessageRequest request =
                new SendMessageRequest("");

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void shouldRejectBlankMessage() {

        SendMessageRequest request =
                new SendMessageRequest("     ");

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void shouldRejectWhitespaceMessage() {

        SendMessageRequest request =
                new SendMessageRequest("\n\t  ");

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void shouldAcceptPolishCharacters() {

        SendMessageRequest request =
                new SendMessageRequest("Czy można powtórzyć ćwiczenie?");

        assertTrue(validator.validate(request).isEmpty());
    }
}