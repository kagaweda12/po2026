package agh.chatanonim.config;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class ChatPropertiesTest {

    @Autowired
    private ChatProperties chatProperties;

    // Test 1 - poprawne wczytanie konfiguracji
    @Test
    void shouldLoadChatProperties() {

        assertEquals(2000, chatProperties.getMaxMessageLength());
        assertEquals(3, chatProperties.getMaxMessages());
        assertEquals(60, chatProperties.getTimeWindowSeconds());
    }

    // Test 2 - odrzucenie niepoprawnej dlugosci wiadomosci
    @Test
    void shouldRejectInvalidMessageLength() {

        ChatProperties properties = new ChatProperties();

        assertThrows(IllegalArgumentException.class,
                () -> properties.setMaxMessageLength(0));

        assertThrows(IllegalArgumentException.class,
                () -> properties.setMaxMessageLength(-100));
    }

    // Test 3 - odrzucenie niepoprawnego limitu wiadomosci
    @Test
    void shouldRejectInvalidMessageLimit() {

        ChatProperties properties = new ChatProperties();

        assertThrows(IllegalArgumentException.class,
                () -> properties.setMaxMessages(0));

        assertThrows(IllegalArgumentException.class,
                () -> properties.setMaxMessages(-1));
    }

    // Test 4 - odrzucenie niepoprawnego okna czasowego
    @Test
    void shouldRejectInvalidTimeWindow() {

        ChatProperties properties = new ChatProperties();

        assertThrows(IllegalArgumentException.class,
                () -> properties.setTimeWindowSeconds(0));

        assertThrows(IllegalArgumentException.class,
                () -> properties.setTimeWindowSeconds(-60));
    }

    // Test 5 - brak dlugosci wiadomosci
    @Test
    void shouldRejectMissingMessageLength() {

        ChatProperties properties = new ChatProperties();

        properties.setMaxMessages(3);
        properties.setTimeWindowSeconds(60);

        assertThrows(IllegalStateException.class,
                properties::validateConfiguration);
    }

    // Test 6 - brak limitu wiadomosci
    @Test
    void shouldRejectMissingMessageLimit() {

        ChatProperties properties = new ChatProperties();

        properties.setMaxMessageLength(2000);
        properties.setTimeWindowSeconds(60);

        assertThrows(IllegalStateException.class,
                properties::validateConfiguration);
    }

    // Test 7 - brak okna czasowego
    @Test
    void shouldRejectMissingTimeWindow() {

        ChatProperties properties = new ChatProperties();

        properties.setMaxMessageLength(2000);
        properties.setMaxMessages(3);

        assertThrows(IllegalStateException.class,
                properties::validateConfiguration);
    }

    // Test 8 - poprawna alternatywna konfiguracja
    @Test
    void shouldAcceptDifferentValidConfiguration() {

        ChatProperties properties = new ChatProperties();

        properties.setMaxMessageLength(1000);
        properties.setMaxMessages(5);
        properties.setTimeWindowSeconds(120);

        assertDoesNotThrow(properties::validateConfiguration);

        assertEquals(1000, properties.getMaxMessageLength());
        assertEquals(5, properties.getMaxMessages());
        assertEquals(120, properties.getTimeWindowSeconds());
    }
}