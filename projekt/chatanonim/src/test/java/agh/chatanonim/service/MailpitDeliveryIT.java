package agh.chatanonim.service;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles({"smtp", "mailpit"})
class MailpitDeliveryIT {

    @Autowired
    private EmailTokenDeliveryService deliveryService;

    @Autowired
    private TokenService tokenService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private JavaMailSenderImpl mailSender;

    // Wyslanie testowego tokenu do lokalnego Mailpita
    @Test
    void shouldSendTokenToLocalMailpit() {

        // Sprawdzenie bazy testowej
        String database = jdbcTemplate.queryForObject(
                "SELECT current_database()",
                String.class
        );

        assertEquals("chatanonim_test", database);

        // Zabezpieczenie przed wysylka poza komputer
        assertEquals("127.0.0.1", mailSender.getHost());
        assertEquals(1025, mailSender.getPort());

        // Przygotowanie danych testowych
        UUID meetingId = UUID.randomUUID();

        String token = tokenService.generateToken();

        // Rzeczywista wysylka przez SMTP
        assertDoesNotThrow(() ->
                deliveryService.sendToken(
                        "student@example.com",
                        meetingId,
                        token
                )
        );
    }
}