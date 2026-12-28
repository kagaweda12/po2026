package agh.chatanonim.web.dto.response;

import agh.chatanonim.model.Survey;
import agh.chatanonim.model.SurveyStatus;

import org.junit.jupiter.api.Test;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SurveyResponseTest {

    @Test
    void shouldConvertPendingSurvey() {

        UUID meetingId = UUID.randomUUID();

        Survey survey = new Survey(meetingId, 1234);

        SurveyResponse response =
                SurveyResponse.from(survey);

        assertEquals(meetingId, response.meetingId());

        assertEquals(
                SurveyStatus.PENDING,
                response.status()
        );

        assertNull(response.score());
        assertNull(response.comment());
    }

    @Test
    void shouldConvertSubmittedSurvey() {

        Survey survey = new Survey(
                UUID.randomUUID(),
                1234
        );

        survey.submit(90, "Dobry wyklad");

        SurveyResponse response =
                SurveyResponse.from(survey);

        assertEquals(
                SurveyStatus.SUBMITTED,
                response.status()
        );

        assertEquals(90, response.score());
        assertEquals("Dobry wyklad", response.comment());
    }

    @Test
    void shouldConvertSkippedSurvey() {

        Survey survey = new Survey(
                UUID.randomUUID(),
                1234
        );

        survey.skip();

        SurveyResponse response =
                SurveyResponse.from(survey);

        assertEquals(
                SurveyStatus.SKIPPED,
                response.status()
        );

        assertNull(response.score());
        assertNull(response.comment());
    }

    @Test
    void shouldPreserveZeroScore() {

        Survey survey = new Survey(
                UUID.randomUUID(),
                1234
        );

        survey.submit(0, null);

        SurveyResponse response =
                SurveyResponse.from(survey);

        assertEquals(0, response.score());
    }

    @Test
    void shouldPreserveNullComment() {

        Survey survey = new Survey(
                UUID.randomUUID(),
                1234
        );

        survey.submit(80, null);

        SurveyResponse response =
                SurveyResponse.from(survey);

        assertNull(response.comment());
    }

    @Test
    void shouldRejectNullSurvey() {

        assertThrows(
                NullPointerException.class,
                () -> SurveyResponse.from(null)
        );
    }

    @Test
    void shouldContainOnlyAllowedFields() {

        var fields = Arrays.stream(
                        SurveyResponse.class
                                .getRecordComponents()
                )
                .map(RecordComponent::getName)
                .toList();

        assertEquals(
                List.of(
                        "meetingId",
                        "status",
                        "score",
                        "comment"
                ),
                fields
        );
    }
}