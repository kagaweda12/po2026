package agh.chatanonim.model;

import org.junit.jupiter.api.Test;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class MeetingTest {

    @Test
    void shouldCreateMeeting() {

        UUID hostId = UUID.randomUUID();

        Meeting meeting = new Meeting("Wykład Java", hostId);

        assertNotNull(meeting.getId());
        assertEquals("Wykład Java", meeting.getName());
        assertEquals(hostId, meeting.getHostId());
        assertEquals(MeetingStatus.REGISTRATION, meeting.getStatus());
    }
}