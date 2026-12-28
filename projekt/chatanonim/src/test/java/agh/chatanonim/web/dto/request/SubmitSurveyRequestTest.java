package agh.chatanonim.web.dto.request;

import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;

import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SubmitSurveyRequestTest {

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
    void shouldAcceptValidSurvey() {

        SubmitSurveyRequest request =
                new SubmitSurveyRequest(
                        85,
                        "Bardzo dobry wyklad"
                );

        assertTrue(validator.validate(request).isEmpty());

        assertEquals(85, request.score());
        assertEquals("Bardzo dobry wyklad", request.comment());
    }

    @Test
    void shouldAcceptMinimumScore() {

        SubmitSurveyRequest request =
                new SubmitSurveyRequest(0, null);

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    void shouldAcceptMaximumScore() {

        SubmitSurveyRequest request =
                new SubmitSurveyRequest(100, null);

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    void shouldRejectNegativeScore() {

        SubmitSurveyRequest request =
                new SubmitSurveyRequest(-1, null);

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void shouldRejectScoreAbove100() {

        SubmitSurveyRequest request =
                new SubmitSurveyRequest(101, null);

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void shouldRejectNullScore() {

        SubmitSurveyRequest request =
                new SubmitSurveyRequest(null, "Komentarz");

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void shouldAcceptNullComment() {

        SubmitSurveyRequest request =
                new SubmitSurveyRequest(75, null);

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    void shouldAcceptEmptyComment() {

        SubmitSurveyRequest request =
                new SubmitSurveyRequest(75, "");

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    void shouldAcceptMaximumCommentLength() {

        SubmitSurveyRequest request =
                new SubmitSurveyRequest(
                        75,
                        "a".repeat(2000)
                );

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    void shouldRejectTooLongComment() {

        SubmitSurveyRequest request =
                new SubmitSurveyRequest(
                        75,
                        "a".repeat(2001)
                );

        assertFalse(validator.validate(request).isEmpty());
    }

    @Test
    void shouldAcceptPolishCharacters() {

        SubmitSurveyRequest request =
                new SubmitSurveyRequest(
                        95,
                        "Świetny wykład, wszystko zrozumiałe."
                );

        assertTrue(validator.validate(request).isEmpty());
    }

    @Test
    void shouldAcceptMultilineComment() {

        SubmitSurveyRequest request =
                new SubmitSurveyRequest(
                        90,
                        "Pierwsza linia\nDruga linia"
                );

        assertTrue(validator.validate(request).isEmpty());
    }
}