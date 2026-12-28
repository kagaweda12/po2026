package agh.chatanonim.web.dto.response;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class SurveyProgressResponseTest {

    private final UUID meetingId = UUID.randomUUID();

    @Test
    void shouldCreateValidProgress() {

        SurveyProgressResponse response =
                new SurveyProgressResponse(
                        meetingId, 30, 22, 3, 5
                );

        assertEquals(meetingId, response.meetingId());
        assertEquals(30, response.total());
        assertEquals(22, response.submitted());
        assertEquals(3, response.skipped());
        assertEquals(5, response.pending());
    }

    @Test
    void shouldAcceptEmptySurveyList() {

        SurveyProgressResponse response =
                new SurveyProgressResponse(
                        meetingId, 0, 0, 0, 0
                );

        assertEquals(0, response.total());
        assertEquals(0, response.pending());
    }

    @Test
    void shouldAcceptAllSubmitted() {

        SurveyProgressResponse response =
                new SurveyProgressResponse(
                        meetingId, 10, 10, 0, 0
                );

        assertEquals(10, response.submitted());
        assertEquals(0, response.pending());
    }

    @Test
    void shouldAcceptAllSkipped() {

        SurveyProgressResponse response =
                new SurveyProgressResponse(
                        meetingId, 10, 0, 10, 0
                );

        assertEquals(10, response.skipped());
    }

    @Test
    void shouldRejectNullMeetingId() {

        assertThrows(
                NullPointerException.class,
                () -> new SurveyProgressResponse(
                        null, 10, 5, 3, 2
                )
        );
    }

    @Test
    void shouldRejectNegativeTotal() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new SurveyProgressResponse(
                        meetingId, -1, 0, 0, 0
                )
        );
    }

    @Test
    void shouldRejectNegativeSubmitted() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new SurveyProgressResponse(
                        meetingId, 5, -1, 3, 3
                )
        );
    }

    @Test
    void shouldRejectNegativeSkipped() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new SurveyProgressResponse(
                        meetingId, 5, 3, -1, 3
                )
        );
    }

    @Test
    void shouldRejectNegativePending() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new SurveyProgressResponse(
                        meetingId, 5, 3, 3, -1
                )
        );
    }

    @Test
    void shouldRejectIncorrectSum() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new SurveyProgressResponse(
                        meetingId, 10, 5, 3, 3
                )
        );
    }
}