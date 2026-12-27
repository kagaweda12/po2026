package agh.chatanonim.web.dto.response;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SurveyResultsResponseTest {

    private final UUID meetingId = UUID.randomUUID();

    @Test
    void shouldCreateValidResults() {

        SurveyResultsResponse response =
                new SurveyResultsResponse(
                        meetingId,
                        3,
                        85.5,
                        List.of("Dobry wyklad", "Ciekawy temat")
                );

        assertEquals(meetingId, response.meetingId());
        assertEquals(3, response.submitted());
        assertEquals(85.5, response.averageScore());
        assertEquals(2, response.comments().size());
    }

    @Test
    void shouldAcceptNoSubmittedSurveys() {

        SurveyResultsResponse response =
                new SurveyResultsResponse(
                        meetingId, 0, null, List.of()
                );

        assertNull(response.averageScore());
        assertTrue(response.comments().isEmpty());
    }

    @Test
    void shouldAcceptZeroAverage() {

        SurveyResultsResponse response =
                new SurveyResultsResponse(
                        meetingId, 5, 0.0, List.of()
                );

        assertEquals(0.0, response.averageScore());
    }

    @Test
    void shouldAcceptMaximumAverage() {

        SurveyResultsResponse response =
                new SurveyResultsResponse(
                        meetingId, 5, 100.0, List.of()
                );

        assertEquals(100.0, response.averageScore());
    }

    @Test
    void shouldRejectNullMeetingId() {

        assertThrows(
                NullPointerException.class,
                () -> new SurveyResultsResponse(
                        null, 5, 80.0, List.of()
                )
        );
    }

    @Test
    void shouldRejectNegativeSubmitted() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new SurveyResultsResponse(
                        meetingId, -1, null, List.of()
                )
        );
    }

    @Test
    void shouldRejectAverageWithoutSurveys() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new SurveyResultsResponse(
                        meetingId, 0, 80.0, List.of()
                )
        );
    }

    @Test
    void shouldRejectMissingAverage() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new SurveyResultsResponse(
                        meetingId, 5, null, List.of()
                )
        );
    }

    @Test
    void shouldRejectNegativeAverage() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new SurveyResultsResponse(
                        meetingId, 5, -1.0, List.of()
                )
        );
    }

    @Test
    void shouldRejectAverageAbove100() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new SurveyResultsResponse(
                        meetingId, 5, 101.0, List.of()
                )
        );
    }

    @Test
    void shouldRejectNaNAverage() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new SurveyResultsResponse(
                        meetingId, 5, Double.NaN, List.of()
                )
        );
    }

    @Test
    void shouldRejectInfiniteAverage() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new SurveyResultsResponse(
                        meetingId,
                        5,
                        Double.POSITIVE_INFINITY,
                        List.of()
                )
        );
    }

    @Test
    void shouldRejectNullComments() {

        assertThrows(
                NullPointerException.class,
                () -> new SurveyResultsResponse(
                        meetingId, 5, 80.0, null
                )
        );
    }

    @Test
    void shouldRejectTooManyComments() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new SurveyResultsResponse(
                        meetingId,
                        1,
                        80.0,
                        List.of("Pierwszy", "Drugi")
                )
        );
    }

    @Test
    void shouldPreventCommentsModification() {

        SurveyResultsResponse response =
                new SurveyResultsResponse(
                        meetingId,
                        2,
                        80.0,
                        List.of("Komentarz")
                );

        assertThrows(
                UnsupportedOperationException.class,
                () -> response.comments().add("Nowy komentarz")
        );
    }

    @Test
    void shouldCreateDefensiveCopyOfComments() {

        List<String> comments = new ArrayList<>();

        comments.add("Pierwszy komentarz");

        SurveyResultsResponse response =
                new SurveyResultsResponse(
                        meetingId, 2, 80.0, comments
                );

        comments.add("Drugi komentarz");

        assertEquals(1, response.comments().size());

        assertEquals(
                "Pierwszy komentarz",
                response.comments().getFirst()
        );
    }
}