package agh.chatanonim.web.dto;

import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.Message;
import agh.chatanonim.model.Registration;

import agh.chatanonim.web.dto.response.ApiErrorResponse;
import agh.chatanonim.web.dto.response.HostRegistrationResponse;
import agh.chatanonim.web.dto.response.MeetingResponse;
import agh.chatanonim.web.dto.response.MessageResponse;
import agh.chatanonim.web.dto.response.ParticipantResponse;
import agh.chatanonim.web.dto.response.RegistrationResponse;
import agh.chatanonim.web.exception.ApiErrorCode;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class ApiSerializationTest {

    @Autowired
    private ObjectMapper objectMapper;

    // Zamiana obiektu Java na JSON
    private JsonNode toJson(Object object) throws Exception {

        String json = objectMapper.writeValueAsString(object);

        return objectMapper.readTree(json);
    }

    @Test
    void shouldSerializeMeetingWithoutHostId()
            throws Exception {

        UUID hostId = UUID.randomUUID();

        Meeting meeting = new Meeting(
                "Wyklad 5",
                hostId
        );

        JsonNode json = toJson(
                MeetingResponse.from(meeting)
        );

        assertEquals(3, json.size());

        assertEquals(
                meeting.getId().toString(),
                json.get("id").asString()
        );

        assertEquals(
                "Wyklad 5",
                json.get("name").asString()
        );

        assertEquals(
                "REGISTRATION",
                json.get("status").asString()
        );

        assertFalse(json.has("hostId"));
        assertFalse(json.toString().contains(hostId.toString()));
    }

    @Test
    void shouldSerializeParticipantWithoutSensitiveData()
            throws Exception {

        UUID meetingId = UUID.randomUUID();

        ParticipantResponse response =
                new ParticipantResponse(meetingId, 4821);

        JsonNode json = toJson(response);

        assertEquals(2, json.size());

        assertEquals(
                meetingId.toString(),
                json.get("meetingId").asString()
        );

        assertEquals(
                4821,
                json.get("anonymousId").asInt()
        );

        assertFalse(json.has("token"));
        assertFalse(json.has("tokenHash"));
        assertFalse(json.has("email"));
        assertFalse(json.has("blocked"));
        assertFalse(json.has("blockReason"));
        assertFalse(json.has("hostId"));
    }

    @Test
    void shouldSerializeRegistrationWithoutEmail()
            throws Exception {

        String email = "student@student.agh.edu.pl";

        Registration registration = new Registration(
                UUID.randomUUID(),
                email
        );

        JsonNode json = toJson(
                RegistrationResponse.from(registration)
        );

        assertEquals(2, json.size());

        assertEquals(
                registration.getMeetingId().toString(),
                json.get("meetingId").asString()
        );

        assertEquals(
                "PENDING",
                json.get("status").asString()
        );

        assertFalse(json.has("email"));
        assertFalse(json.has("id"));
        assertFalse(json.has("token"));

        assertFalse(json.toString().contains(email));
    }

    @Test
    void shouldSerializeRegistrationForHost()
            throws Exception {

        String email = "student@student.agh.edu.pl";

        Registration registration = new Registration(
                UUID.randomUUID(),
                email
        );

        JsonNode json = toJson(
                HostRegistrationResponse.from(registration)
        );

        assertEquals(4, json.size());

        assertEquals(
                registration.getId().toString(),
                json.get("id").asString()
        );

        assertEquals(
                registration.getMeetingId().toString(),
                json.get("meetingId").asString()
        );

        assertEquals(
                email,
                json.get("email").asString()
        );

        assertEquals(
                "PENDING",
                json.get("status").asString()
        );

        assertFalse(json.has("token"));
        assertFalse(json.has("tokenHash"));
        assertFalse(json.has("anonymousId"));
    }

    @Test
    void shouldSerializeParticipantQuestion()
            throws Exception {

        Message message = new Message(
                UUID.randomUUID(),
                1234,
                null,
                "Przykladowe pytanie"
        );

        JsonNode json = toJson(
                MessageResponse.from(message)
        );

        assertEquals(6, json.size());

        assertEquals(
                "QUESTION",
                json.get("type").asString()
        );

        assertEquals(
                1234,
                json.get("authorId").asInt()
        );

        assertEquals(
                "Przykladowe pytanie",
                json.get("text").asString()
        );

        assertTrue(json.get("replyToId").isNull());

        assertFalse(json.has("email"));
        assertFalse(json.has("token"));
        assertFalse(json.has("tokenHash"));
        assertFalse(json.has("hostId"));
    }

    @Test
    void shouldSerializeHostMessage()
            throws Exception {

        Message message = new Message(
                UUID.randomUUID(),
                null,
                null,
                "Witam wszystkich"
        );

        JsonNode json = toJson(
                MessageResponse.from(message)
        );

        assertEquals(
                "HOST_MESSAGE",
                json.get("type").asString()
        );

        assertTrue(json.get("authorId").isNull());
        assertTrue(json.get("replyToId").isNull());

        assertFalse(json.has("hostId"));
        assertFalse(json.has("email"));
    }

    @Test
    void shouldSerializeHostReply()
            throws Exception {

        UUID questionId = UUID.randomUUID();

        Message message = new Message(
                UUID.randomUUID(),
                null,
                questionId,
                "Odpowiedz prowadzacego"
        );

        JsonNode json = toJson(
                MessageResponse.from(message)
        );

        assertEquals(
                "HOST_REPLY",
                json.get("type").asString()
        );

        assertEquals(
                questionId.toString(),
                json.get("replyToId").asString()
        );

        assertTrue(json.get("authorId").isNull());

        assertFalse(json.has("hostId"));
        assertFalse(json.has("email"));
    }

    @Test
    void shouldSerializePolishCharacters()
            throws Exception {

        String text = "Czy można powtórzyć ćwiczenie?";

        Message message = new Message(
                UUID.randomUUID(),
                1234,
                null,
                text
        );

        JsonNode json = toJson(
                MessageResponse.from(message)
        );

        assertEquals(text, json.get("text").asString());
    }

    @Test
    void shouldSerializeSpecialCharacters()
            throws Exception {

        String text = "Test \"JSON\" \n Druga linia \t \\";

        Message message = new Message(
                UUID.randomUUID(),
                1234,
                null,
                text
        );

        JsonNode json = toJson(
                MessageResponse.from(message)
        );

        assertEquals(text, json.get("text").asString());
    }

    @Test
    void shouldSerializeErrorWithoutInternalDetails()
            throws Exception {

        ApiErrorResponse response =
                new ApiErrorResponse(
                        500,
                        ApiErrorCode.INTERNAL_ERROR,
                        "Wewnetrzny blad serwera"
                );

        JsonNode json = toJson(response);

        assertEquals(3, json.size());

        assertEquals(
                500,
                json.get("status").asInt()
        );

        assertEquals(
                "INTERNAL_ERROR",
                json.get("code").asString()
        );

        assertEquals(
                "Wewnetrzny blad serwera",
                json.get("message").asString()
        );

        assertFalse(json.has("exception"));
        assertFalse(json.has("stackTrace"));
        assertFalse(json.has("trace"));
        assertFalse(json.has("sql"));
        assertFalse(json.has("cause"));
    }
}