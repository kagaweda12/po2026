package agh.chatanonim.config;

import org.junit.jupiter.api.Test;

import org.springframework.security.crypto.password.PasswordEncoder;

import static org.junit.jupiter.api.Assertions.*;

class PasswordConfigTest {

    private final PasswordEncoder passwordEncoder =
            new PasswordConfig().passwordEncoder();

    // 1. Poprawna weryfikacja hasla
    @Test
    void shouldAcceptCorrectPassword() {

        String password = "TestPassword123!";

        String hash = passwordEncoder.encode(password);

        assertNotNull(hash);
        assertNotEquals(password, hash);
        assertTrue(passwordEncoder.matches(password, hash));
    }

    // 2. Odrzucenie nieprawidlowego hasla
    @Test
    void shouldRejectIncorrectPassword() {

        String hash = passwordEncoder.encode(
                "TestPassword123!"
        );

        assertFalse(
                passwordEncoder.matches("WrongPassword!", hash)
        );
    }

    // 3. Rozne hashe dla tego samego hasla
    @Test
    void shouldGenerateDifferentHashesForSamePassword() {

        String password = "TestPassword123!";

        String firstHash = passwordEncoder.encode(password);
        String secondHash = passwordEncoder.encode(password);

        assertNotEquals(firstHash, secondHash);
    }
}