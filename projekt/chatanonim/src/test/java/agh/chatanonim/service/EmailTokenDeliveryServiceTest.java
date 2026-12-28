package agh.chatanonim.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.mockito.ArgumentCaptor;

import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EmailTokenDeliveryServiceTest {

    private JavaMailSender mailSender;
    private EmailTokenDeliveryService deliveryService;

    private UUID meetingId;

    private static final String SENDER =
            "chatanonim@example.com";

    private static final String EMAIL =
            "student@student.agh.edu.pl";

    private static final String TOKEN =
            "testowy_token_dostepu";

    @BeforeEach
    void setUp() {

        // Symulacja serwera pocztowego
        mailSender = mock(JavaMailSender.class);

        deliveryService = new EmailTokenDeliveryService(
                mailSender,
                SENDER
        );

        meetingId = UUID.randomUUID();
    }

    // 1. Poprawne przygotowanie indywidualnej wiadomosci
    @Test
    void shouldSendIndividualEmailWithToken() {

        deliveryService.sendToken(
                EMAIL,
                meetingId,
                TOKEN
        );

        // Przechwycenie przygotowanej wiadomosci
        ArgumentCaptor<SimpleMailMessage> captor =
                ArgumentCaptor.forClass(SimpleMailMessage.class);

        verify(mailSender, times(1))
                .send(captor.capture());

        SimpleMailMessage message = captor.getValue();

        // Sprawdzenie nadawcy i odbiorcy
        assertEquals(SENDER, message.getFrom());

        assertArrayEquals(
                new String[]{EMAIL},
                message.getTo()
        );

        // Brak dodatkowych odbiorcow
        assertNull(message.getCc());
        assertNull(message.getBcc());

        // Sprawdzenie tematu
        assertEquals(
                "ChatAnonim - dostep do spotkania",
                message.getSubject()
        );

        // Sprawdzenie tresci wiadomosci
        String text = message.getText();

        assertNotNull(text);
        assertTrue(text.contains(meetingId.toString()));
        assertTrue(text.contains(TOKEN));

        // Brak zbednych danych w tresci
        assertFalse(text.contains(EMAIL));
        assertFalse(text.contains("tokenHash"));
        assertFalse(text.contains("anonymousId"));

        // Token nie moze znajdowac sie w temacie
        assertFalse(message.getSubject().contains(TOKEN));
    }

    // 2. Odrzucenie niekompletnych danych
    @Test
    void shouldRejectMissingDeliveryData() {

        assertThrows(
                TokenDeliveryException.class,
                () -> deliveryService.sendToken(
                        null, meetingId, TOKEN
                )
        );

        assertThrows(
                TokenDeliveryException.class,
                () -> deliveryService.sendToken(
                        "   ", meetingId, TOKEN
                )
        );

        assertThrows(
                TokenDeliveryException.class,
                () -> deliveryService.sendToken(
                        EMAIL, null, TOKEN
                )
        );

        assertThrows(
                TokenDeliveryException.class,
                () -> deliveryService.sendToken(
                        EMAIL, meetingId, null
                )
        );

        assertThrows(
                TokenDeliveryException.class,
                () -> deliveryService.sendToken(
                        EMAIL, meetingId, "  "
                )
        );

        // Brak proby wyslania wiadomosci
        verifyNoInteractions(mailSender);
    }

    // 3. Ochrona przed dodatkowymi odbiorcami
    @Test
    void shouldRejectAdditionalRecipientsAndHeaders() {

        String[] invalidEmails = {

                EMAIL + ",other@example.com",

                EMAIL + ";other@example.com",

                EMAIL + "\r\nBcc: other@example.com",

                EMAIL + "\nCc: other@example.com"
        };

        for (String invalidEmail : invalidEmails) {

            assertThrows(
                    TokenDeliveryException.class,
                    () -> deliveryService.sendToken(
                            invalidEmail,
                            meetingId,
                            TOKEN
                    )
            );
        }

        verifyNoInteractions(mailSender);
    }

    // 4. Bezpieczna obsluga awarii serwera pocztowego
    @Test
    void shouldHandleMailFailureWithoutExposingData() {

        // Symulacja bledu zawierajacego dane poufne
        doThrow(new MailSendException(
                "Blad SMTP " + EMAIL + " " + TOKEN
        )).when(mailSender).send(any(SimpleMailMessage.class));

        TokenDeliveryException exception = assertThrows(
                TokenDeliveryException.class,
                () -> deliveryService.sendToken(
                        EMAIL,
                        meetingId,
                        TOKEN
                )
        );

        // Bezpieczny komunikat bledu
        assertEquals(
                "Nie udalo sie wyslac tokenu dostepu.",
                exception.getMessage()
        );

        assertFalse(exception.getMessage().contains(EMAIL));
        assertFalse(exception.getMessage().contains(TOKEN));

        // Brak oryginalnego wyjatku z danymi poufnymi
        assertNull(exception.getCause());

        verify(mailSender, times(1))
                .send(any(SimpleMailMessage.class));
    }
}