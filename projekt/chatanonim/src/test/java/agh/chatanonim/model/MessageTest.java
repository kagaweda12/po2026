package agh.chatanonim.model;

import org.junit.jupiter.api.Test;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class MessageTest {

    @Test
    void shouldCreateQuestion() {

        UUID meetingId = UUID.randomUUID();

        Message question = new Message(
                meetingId,
                4821,
                null,
                "Przykładowe pytanie"
        );

        assertNotNull(question.getId());
        assertEquals(meetingId, question.getMeetingId());
        assertEquals(Integer.valueOf(4821), question.getAuthorId());
        assertNull(question.getReplyToId());
        assertEquals("Przykładowe pytanie", question.getText());
        assertFalse(question.isHostMessage());
    }

    @Test
    void shouldCreateAnswer() {

        UUID meetingId = UUID.randomUUID();

        Message question = new Message(
                meetingId,
                4821,
                null,
                "Przykładowe pytanie"
        );

        Message answer = new Message(
                meetingId,
                null,
                question.getId(),
                "Przykładowa odpowiedź"
        );

        assertNotNull(answer.getId());
        assertNull(answer.getAuthorId());
        assertEquals(question.getId(), answer.getReplyToId());
        assertEquals(meetingId, answer.getMeetingId());
        assertEquals("Przykładowa odpowiedź", answer.getText());
        assertTrue(answer.isHostMessage());
    }
}