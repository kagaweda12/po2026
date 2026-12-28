package agh.chatanonim.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class TestTokenDeliveryServiceTest {

    private TestTokenDeliveryService tokenDeliveryService;
    private UUID meetingId;

    @BeforeEach
    void setUp() {
        tokenDeliveryService = new TestTokenDeliveryService();
        meetingId = UUID.randomUUID();
    }

    @Test
    void shouldSendTokenSuccessfully() {

        tokenDeliveryService.sendToken(
                "student@student.agh.edu.pl", meetingId, "token123"
        );

        assertEquals(1, tokenDeliveryService.getSentTokens().size());

        TestTokenDeliveryService.SentToken sentToken =
                tokenDeliveryService.getSentTokens().getFirst();

        assertEquals("student@student.agh.edu.pl", sentToken.email());
        assertEquals(meetingId, sentToken.meetingId());
        assertEquals("token123", sentToken.token());
    }

    @Test
    void shouldSendMultipleTokens() {

        tokenDeliveryService.sendToken(
                "student1@student.agh.edu.pl", meetingId, "token1"
        );

        tokenDeliveryService.sendToken(
                "student2@student.agh.edu.pl", meetingId, "token2"
        );

        assertEquals(2, tokenDeliveryService.getSentTokens().size());

        assertEquals("token1",
                tokenDeliveryService.getSentTokens().getFirst().token());

        assertEquals("token2",
                tokenDeliveryService.getSentTokens().get(1).token());
    }

    @Test
    void shouldThrowExceptionAtSelectedAttempt() {

        tokenDeliveryService.failAtAttempt(2);

        tokenDeliveryService.sendToken(
                "student1@student.agh.edu.pl", meetingId, "token1"
        );

        assertThrows(TokenDeliveryException.class, () ->
                tokenDeliveryService.sendToken(
                        "student2@student.agh.edu.pl", meetingId, "token2"
                )
        );

        assertEquals(1, tokenDeliveryService.getSentTokens().size());
    }

    @Test
    void shouldResetService() {

        tokenDeliveryService.failAtAttempt(2);

        tokenDeliveryService.sendToken(
                "student1@student.agh.edu.pl", meetingId, "token1"
        );

        tokenDeliveryService.reset();

        assertTrue(tokenDeliveryService.getSentTokens().isEmpty());

        assertDoesNotThrow(() ->
                tokenDeliveryService.sendToken(
                        "student2@student.agh.edu.pl", meetingId, "token2"
                )
        );
    }

    @Test
    void shouldNotAllowModificationOfSentTokensList() {

        tokenDeliveryService.sendToken(
                "student@student.agh.edu.pl", meetingId, "token123"
        );

        assertThrows(UnsupportedOperationException.class, () ->
                tokenDeliveryService.getSentTokens().clear()
        );
    }
}