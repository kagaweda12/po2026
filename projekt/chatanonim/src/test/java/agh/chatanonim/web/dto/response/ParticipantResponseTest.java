package agh.chatanonim.web.dto.response;

import org.junit.jupiter.api.Test;

import java.lang.reflect.RecordComponent;
import java.util.Arrays;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class ParticipantResponseTest {

    @Test
    void shouldCreateParticipantResponse() {

        UUID meetingId = UUID.randomUUID();

        ParticipantResponse response =
                new ParticipantResponse(meetingId, 4821);

        assertEquals(meetingId, response.meetingId());
        assertEquals(4821, response.anonymousId());
    }

    @Test
    void shouldAcceptMinimumAnonymousId() {

        ParticipantResponse response =
                new ParticipantResponse(
                        UUID.randomUUID(),
                        1000
                );

        assertEquals(1000, response.anonymousId());
    }

    @Test
    void shouldAcceptMaximumAnonymousId() {

        ParticipantResponse response =
                new ParticipantResponse(
                        UUID.randomUUID(),
                        9999
                );

        assertEquals(9999, response.anonymousId());
    }

    @Test
    void shouldRejectTooSmallAnonymousId() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ParticipantResponse(
                        UUID.randomUUID(),
                        999
                )
        );
    }

    @Test
    void shouldRejectTooLargeAnonymousId() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ParticipantResponse(
                        UUID.randomUUID(),
                        10000
                )
        );
    }

    @Test
    void shouldRejectNullMeetingId() {

        assertThrows(
                NullPointerException.class,
                () -> new ParticipantResponse(
                        null,
                        4821
                )
        );
    }

    @Test
    void shouldNotExposeTokenHash() {

        assertThrows(
                NoSuchMethodException.class,
                () -> ParticipantResponse.class
                        .getMethod("tokenHash")
        );
    }

    @Test
    void shouldNotExposeBlockReason() {

        assertThrows(
                NoSuchMethodException.class,
                () -> ParticipantResponse.class
                        .getMethod("blockReason")
        );
    }

    @Test
    void shouldNotExposeEmail() {

        assertThrows(
                NoSuchMethodException.class,
                () -> ParticipantResponse.class
                        .getMethod("email")
        );
    }

    @Test
    void shouldContainOnlyAllowedFields() {

        var fields = Arrays.stream(
                        ParticipantResponse.class
                                .getRecordComponents()
                )
                .map(RecordComponent::getName)
                .toList();

        assertEquals(2, fields.size());
        assertTrue(fields.contains("meetingId"));
        assertTrue(fields.contains("anonymousId"));
    }
}