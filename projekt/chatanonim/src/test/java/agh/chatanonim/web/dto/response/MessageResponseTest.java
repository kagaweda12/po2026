package agh.chatanonim.web.dto.response;

import agh.chatanonim.model.Message;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class MessageResponseTest {

    @Test
    void shouldConvertParticipantQuestion() {

        UUID meetingId = UUID.randomUUID();

        Message message = new Message(
                meetingId,
                1234,
                null,
                "Pytanie uczestnika"
        );

        MessageResponse response =
                MessageResponse.from(message);

        assertEquals(message.getId(), response.id());
        assertEquals(meetingId, response.meetingId());
        assertEquals(1234, response.authorId());
        assertNull(response.replyToId());
        assertEquals("Pytanie uczestnika", response.text());
        assertEquals(MessageType.QUESTION, response.type());
    }

    @Test
    void shouldConvertHostMessage() {

        Message message = new Message(
                UUID.randomUUID(),
                null,
                null,
                "Witam wszystkich"
        );

        MessageResponse response =
                MessageResponse.from(message);

        assertNull(response.authorId());
        assertNull(response.replyToId());

        assertEquals(
                MessageType.HOST_MESSAGE,
                response.type()
        );
    }

    @Test
    void shouldConvertHostReply() {

        UUID questionId = UUID.randomUUID();

        Message message = new Message(
                UUID.randomUUID(),
                null,
                questionId,
                "Odpowiedz prowadzacego"
        );

        MessageResponse response =
                MessageResponse.from(message);

        assertNull(response.authorId());
        assertEquals(questionId, response.replyToId());

        assertEquals(
                MessageType.HOST_REPLY,
                response.type()
        );
    }

    @Test
    void shouldPreserveMessageId() {

        UUID messageId = UUID.randomUUID();

        Message message = new Message(
                messageId,
                UUID.randomUUID(),
                5678,
                null,
                "Test"
        );

        MessageResponse response =
                MessageResponse.from(message);

        assertEquals(messageId, response.id());
    }

    @Test
    void shouldPreservePolishCharacters() {

        String text = "Czy można powtórzyć ćwiczenie?";

        Message message = new Message(
                UUID.randomUUID(),
                3456,
                null,
                text
        );

        MessageResponse response =
                MessageResponse.from(message);

        assertEquals(text, response.text());
    }

    @Test
    void shouldRejectNullMessage() {

        assertThrows(
                NullPointerException.class,
                () -> MessageResponse.from(null)
        );
    }
}