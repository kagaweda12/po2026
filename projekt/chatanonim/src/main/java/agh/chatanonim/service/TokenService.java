package agh.chatanonim.service;

import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class TokenService {

    // Generator bezpiecznych liczb losowych
    private final SecureRandom secureRandom = new SecureRandom();

    // Dlugosc tokenu w bajtach
    private static final int TOKEN_SIZE = 32;

    // Generowanie losowego tokenu
    public String generateToken() {

        byte[] bytes = new byte[TOKEN_SIZE];

        secureRandom.nextBytes(bytes);

        return Base64.getUrlEncoder()
                .withoutPadding()
                .encodeToString(bytes);
    }

    // Obliczanie hasha tokenu
    public String hashToken(String token) {

        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException(
                    "Token nie moze byc pusty");
        }

        try {

            MessageDigest digest =
                    MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(
                    token.getBytes(StandardCharsets.UTF_8));

            return HexFormat.of().formatHex(hash);

        } catch (NoSuchAlgorithmException e) {

            throw new IllegalStateException(
                    "Brak algorytmu SHA-256", e);
        }
    }

    // Sprawdzenie formatu tokenu
    public boolean isValidTokenFormat(String token) {

        if (token == null) {
            return false;
        }

        return token.matches("[A-Za-z0-9_-]{43}");
    }
}