package agh.chatanonim.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import jakarta.annotation.PostConstruct;

@Component
@ConfigurationProperties(prefix = "chat")
public class ChatProperties {

    // Maksymalna dlugosc wiadomosci
    private int maxMessageLength;

    // Maksymalna liczba wiadomosci
    private int maxMessages;

    // Dlugosc okna czasowego w sekundach
    private int timeWindowSeconds;

    public int getMaxMessageLength() {
        return maxMessageLength;
    }

    public void setMaxMessageLength(int maxMessageLength) {

        if (maxMessageLength <= 0) {
            throw new IllegalArgumentException(
                    "Dlugosc wiadomosci musi byc dodatnia"
            );
        }

        this.maxMessageLength = maxMessageLength;
    }

    public int getMaxMessages() {
        return maxMessages;
    }

    public void setMaxMessages(int maxMessages) {

        if (maxMessages <= 0) {
            throw new IllegalArgumentException(
                    "Limit wiadomosci musi byc dodatni"
            );
        }

        this.maxMessages = maxMessages;
    }

    public int getTimeWindowSeconds() {
        return timeWindowSeconds;
    }

    public void setTimeWindowSeconds(int timeWindowSeconds) {

        if (timeWindowSeconds <= 0) {
            throw new IllegalArgumentException(
                    "Okno czasowe musi byc dodatnie"
            );
        }

        this.timeWindowSeconds = timeWindowSeconds;
    }
    // Sprawdzenie kompletnosci konfiguracji
    @PostConstruct
    public void validateConfiguration() {

        if (maxMessageLength <= 0) {
            throw new IllegalStateException(
                    "Brak poprawnej konfiguracji dlugosci wiadomosci"
            );
        }

        if (maxMessages <= 0) {
            throw new IllegalStateException(
                    "Brak poprawnej konfiguracji limitu wiadomosci"
            );
        }

        if (timeWindowSeconds <= 0) {
            throw new IllegalStateException(
                    "Brak poprawnej konfiguracji okna czasowego"
            );
        }
    }
}