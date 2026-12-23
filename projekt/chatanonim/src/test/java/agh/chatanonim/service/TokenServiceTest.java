package agh.chatanonim.service;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TokenServiceTest {

    private TokenService tokenService;

    // Utworzenie obiektu przed kazdym testem
    @BeforeEach
    void setUp() {
        tokenService = new TokenService();
    }

    // Test 1 - generowanie tokenu
    @Test
    void shouldGenerateToken() {

        String token = tokenService.generateToken();

        assertNotNull(token);
        assertFalse(token.isBlank());
    }

    // Test 2 - sprawdzenie dlugosci tokenu
    @Test
    void shouldGenerateTokenWithCorrectLength() {

        String token = tokenService.generateToken();

        assertEquals(43, token.length());
    }

    // Test 3 - poprawny format wygenerowanego tokenu
    @Test
    void shouldGenerateValidTokenFormat() {

        String token = tokenService.generateToken();

        assertTrue(tokenService.isValidTokenFormat(token));
    }

    // Test 4 - dwa wygenerowane tokeny powinny byc rozne
    @Test
    void shouldGenerateDifferentTokens() {

        String token1 = tokenService.generateToken();
        String token2 = tokenService.generateToken();

        assertNotEquals(token1, token2);
    }

    // Test 5 - dlugosc i format hasha
    @Test
    void shouldGenerateCorrectHashFormat() {

        String token = tokenService.generateToken();

        String hash = tokenService.hashToken(token);

        assertNotNull(hash);
        assertEquals(64, hash.length());
        assertTrue(hash.matches("[0-9a-f]{64}"));
    }

    // Test 6 - ten sam token daje ten sam hash
    @Test
    void shouldGenerateSameHashForSameToken() {

        String token = tokenService.generateToken();

        String hash1 = tokenService.hashToken(token);
        String hash2 = tokenService.hashToken(token);

        assertEquals(hash1, hash2);
    }

    // Test 7 - sprawdzenie poprawnosci SHA-256
    @Test
    void shouldCalculateCorrectSha256() {

        String hash = tokenService.hashToken("abc");

        String expectedHash =
                "ba7816bf8f01cfea414140de5dae2223" +
                        "b00361a396177a9cb410ff61f20015ad";

        assertEquals(expectedHash, hash);
    }

    // Test 8 - proba hashowania pustego tokenu
    @Test
    void shouldRejectEmptyToken() {

        assertThrows(IllegalArgumentException.class, () -> {
            tokenService.hashToken("");
        });

        assertThrows(IllegalArgumentException.class, () -> {
            tokenService.hashToken("   ");
        });

        assertThrows(IllegalArgumentException.class, () -> {
            tokenService.hashToken(null);
        });
    }

    // Test 9 - nieprawidlowa dlugosc tokenu
    @Test
    void shouldRejectInvalidTokenLength() {

        String shortToken = "a".repeat(42);
        String longToken = "a".repeat(44);

        assertFalse(tokenService.isValidTokenFormat(shortToken));
        assertFalse(tokenService.isValidTokenFormat(longToken));
    }

    // Test 10 - niedozwolone znaki w tokenie
    @Test
    void shouldRejectInvalidCharacters() {

        String token = "a".repeat(42) + "@";

        assertFalse(tokenService.isValidTokenFormat(token));
    }

    // Test 11 - token o wartosci null
    @Test
    void shouldRejectNullToken() {

        assertFalse(tokenService.isValidTokenFormat(null));
    }
}