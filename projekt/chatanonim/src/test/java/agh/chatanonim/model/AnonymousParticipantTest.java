package agh.chatanonim.model;

import org.junit.jupiter.api.Test;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class AnonymousParticipantTest {

    @Test
    void shouldCreateAnonymousParticipant() {

        UUID meetingId = UUID.randomUUID();

        AnonymousParticipant participant =
                new AnonymousParticipant(
                        meetingId,
                        4821,
                        "testHash"
                );

        assertEquals(meetingId, participant.getMeetingId());
        assertEquals(4821, participant.getAnonymousId());
        assertEquals("testHash", participant.getTokenHash());
        assertFalse(participant.isBlocked());
    }

    @Test
    void shouldBlockParticipant() {

        AnonymousParticipant participant =
                new AnonymousParticipant(
                        UUID.randomUUID(),
                        4821,
                        "testHash"
                );

        participant.block();

        assertTrue(participant.isBlocked());
    }
}