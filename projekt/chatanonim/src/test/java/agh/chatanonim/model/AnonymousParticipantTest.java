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
    @Test
    void shouldHaveNoBlockReasonForNewParticipant() {

        AnonymousParticipant participant =
                new AnonymousParticipant(
                        UUID.randomUUID(),
                        4821,
                        "testHash"
                );

        assertFalse(participant.isBlocked());
        assertNull(participant.getBlockReason());
    }
    @Test
    void shouldSetManualBlockReason() {

        AnonymousParticipant participant =
                new AnonymousParticipant(
                        UUID.randomUUID(),
                        4821,
                        "testHash"
                );

        participant.block();

        assertTrue(participant.isBlocked());

        assertEquals(
                BlockReason.MANUAL,
                participant.getBlockReason()
        );
    }
    @Test
    void shouldNotOverwriteExistingBlockReason() {

        AnonymousParticipant participant =
                new AnonymousParticipant(
                        UUID.randomUUID(),
                        4821,
                        "testHash",
                        BlockReason.SPAM
                );

        // Ponowna proba zablokowania
        participant.block();

        assertTrue(participant.isBlocked());

        assertEquals(
                BlockReason.SPAM,
                participant.getBlockReason()
        );
    }
}