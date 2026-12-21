package agh.chatanonim.model;

import org.junit.jupiter.api.Test;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SurveyTest {

    @Test
    void shouldCreateSurvey() {

        UUID meetingId = UUID.randomUUID();
        Survey survey = new Survey(meetingId, 4821);

        assertEquals(meetingId, survey.getMeetingId());
        assertEquals(4821, survey.getAnonymousId());
        assertNull(survey.getScore());
        assertNull(survey.getComment());
        assertEquals(SurveyStatus.PENDING,
                survey.getStatus());
    }

    @Test
    void shouldSubmitSurvey() {

        Survey survey = new Survey(UUID.randomUUID(), 4821);

        survey.submit(85, "Ciekawe spotkanie");

        assertEquals(Integer.valueOf(85), survey.getScore());
        assertEquals("Ciekawe spotkanie", survey.getComment());
        assertEquals(SurveyStatus.SUBMITTED,
                survey.getStatus());
    }

    @Test
    void shouldAcceptZeroScore() {

        Survey survey = new Survey(UUID.randomUUID(), 4821);

        survey.submit(0, null);

        assertEquals(Integer.valueOf(0), survey.getScore());
        assertNull(survey.getComment());
        assertEquals(SurveyStatus.SUBMITTED,
                survey.getStatus());
    }

    @Test
    void shouldRejectInvalidScore() {

        Survey survey = new Survey(UUID.randomUUID(), 4821);

        assertThrows(IllegalArgumentException.class,
                () -> survey.submit(-1, null));

        assertThrows(IllegalArgumentException.class,
                () -> survey.submit(101, null));

        assertThrows(IllegalArgumentException.class,
                () -> survey.submit(null, null));

        assertEquals(SurveyStatus.PENDING,
                survey.getStatus());
        assertNull(survey.getScore());
    }

    @Test
    void shouldSkipSurvey() {

        Survey survey = new Survey(UUID.randomUUID(), 4821);

        survey.skip();

        assertEquals(SurveyStatus.SKIPPED,
                survey.getStatus());
        assertNull(survey.getScore());
        assertNull(survey.getComment());
    }

    @Test
    void shouldPreventDoubleSubmission() {

        Survey survey = new Survey(UUID.randomUUID(), 4821);

        survey.submit(80, null);

        assertThrows(IllegalStateException.class,
                () -> survey.submit(90, null));

        assertEquals(Integer.valueOf(80), survey.getScore());
    }

    @Test
    void shouldPreventSubmissionAfterSkipping() {

        Survey survey = new Survey(UUID.randomUUID(), 4821);

        survey.skip();

        assertThrows(IllegalStateException.class,
                () -> survey.submit(80, null));
    }
}