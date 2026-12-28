package agh.chatanonim.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Profile;

import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import org.springframework.stereotype.Service;

import java.util.UUID;

// Wysylanie tokenow dostepu przez poczte elektroniczna
@Service
@Profile("smtp & !test")
public class EmailTokenDeliveryService implements TokenDeliveryService {

    private final JavaMailSender mailSender;
    private final String senderAddress;

    public EmailTokenDeliveryService(
            JavaMailSender mailSender,
            @Value("${chat.mail.from}") String senderAddress) {

        this.mailSender = mailSender;

        if (senderAddress == null || senderAddress.isBlank()
                || senderAddress.contains("\r")
                || senderAddress.contains("\n")) {

            throw new IllegalArgumentException(
                    "Nieprawidlowy adres nadawcy"
            );
        }

        this.senderAddress = senderAddress;
    }

    // Wyslanie indywidualnej wiadomosci do uczestnika
    @Override
    public void sendToken(
            String email,
            UUID meetingId,
            String token) {

        validateData(email, meetingId, token);

        SimpleMailMessage message = new SimpleMailMessage();

        // Przygotowanie wiadomosci
        message.setFrom(senderAddress);
        message.setTo(email);

        message.setSubject(
                "ChatAnonim - dostep do spotkania"
        );

        message.setText(
                createMessageContent(meetingId, token)
        );

        try {

            mailSender.send(message);

        } catch (MailException exception) {

            // Nie ujawniamy adresu email ani tokenu
            throw new TokenDeliveryException(
                    "Nie udalo sie wyslac tokenu dostepu."
            );
        }
    }

    // Sprawdzenie danych potrzebnych do wysylki
    private void validateData(
            String email,
            UUID meetingId,
            String token) {

        if (email == null || email.isBlank()
                || meetingId == null
                || token == null || token.isBlank()) {

            throw new TokenDeliveryException(
                    "Nieprawidlowe dane do wysylki tokenu."
            );
        }

        // Ochrona przed dodatkowymi odbiorcami i naglowkami
        if (email.contains("\r")
                || email.contains("\n")
                || email.contains(",")
                || email.contains(";")) {

            throw new TokenDeliveryException(
                    "Nieprawidlowy adres odbiorcy."
            );
        }
    }

    // Przygotowanie tresci wiadomosci
    private String createMessageContent(
            UUID meetingId,
            String token) {

        return """
                Witaj!

                Twoje zgłoszenie do spotkania zostało zaakceptowane.

                Aby dołączyć do anonimowego czatu, uruchom
                aplikację ChatAnonim i wprowadź poniższe dane.

                Identyfikator spotkania:
                %s

                Token dostępu:
                %s

                Token jest przeznaczony wyłącznie dla Ciebie.
                Nie udostępniaj go innym osobom.

                Zachowaj tę wiadomość do zakończenia spotkania.

                Wiadomość została wygenerowana automatycznie.
                Prosimy na nią nie odpowiadać.

                ChatAnonim
                """.formatted(meetingId, token);
    }
}