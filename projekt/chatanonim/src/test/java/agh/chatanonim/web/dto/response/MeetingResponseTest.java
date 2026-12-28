package agh.chatanonim.web.dto.response;

import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class MeetingResponseTest {

    @Test
    void shouldConvertNewMeeting() {

        Meeting meeting = new Meeting(
                "Wyklad 5",
                UUID.randomUUID()
        );

        MeetingResponse response =
                MeetingResponse.from(meeting);

        assertEquals(meeting.getId(), response.id());
        assertEquals("Wyklad 5", response.name());

        assertEquals(
                MeetingStatus.REGISTRATION,
                response.status()
        );
    }

    @Test
    void shouldPreserveChatStatus() {

        Meeting meeting = new Meeting(
                UUID.randomUUID(),
                "Spotkanie",
                UUID.randomUUID(),
                MeetingStatus.CHAT
        );

        MeetingResponse response =
                MeetingResponse.from(meeting);

        assertEquals(MeetingStatus.CHAT, response.status());
    }

    @Test
    void shouldPreserveSurveyStatus() {

        Meeting meeting = new Meeting(
                UUID.randomUUID(),
                "Spotkanie",
                UUID.randomUUID(),
                MeetingStatus.SURVEY
        );

        MeetingResponse response =
                MeetingResponse.from(meeting);

        assertEquals(MeetingStatus.SURVEY, response.status());
    }

    @Test
    void shouldPreserveFinishedStatus() {

        Meeting meeting = new Meeting(
                UUID.randomUUID(),
                "Spotkanie",
                UUID.randomUUID(),
                MeetingStatus.FINISHED
        );

        MeetingResponse response =
                MeetingResponse.from(meeting);

        assertEquals(
                MeetingStatus.FINISHED,
                response.status()
        );
    }

    @Test
    void shouldNotExposeHostId() {

        assertThrows(
                NoSuchMethodException.class,
                () -> MeetingResponse.class.getMethod("hostId")
        );
    }

    @Test
    void shouldRejectNullMeeting() {

        assertThrows(
                NullPointerException.class,
                () -> MeetingResponse.from(null)
        );
    }
}