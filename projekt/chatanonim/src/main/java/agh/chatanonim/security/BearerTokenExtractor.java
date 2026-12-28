package agh.chatanonim.security;

// Wspolna obsluga tokenow uczestnikow
public final class BearerTokenExtractor {

    private static final String PREFIX = "Bearer ";

    // Klasa pomocnicza bez tworzenia obiektow
    private BearerTokenExtractor() {
    }

    // Pobranie tokenu z naglowka Authorization
    public static String extract(String authorization) {

        // Sprawdzenie obecnosci naglowka i prefiksu
        if (authorization == null
                || !authorization.regionMatches(
                true, 0, PREFIX, 0, PREFIX.length())) {

            throw new SecurityException(
                    "Brak dostepu do spotkania"
            );
        }

        // Usuniecie prefiksu Bearer
        String token = authorization.substring(PREFIX.length());

        // Odrzucenie pustego tokenu
        if (token.isBlank()) {

            throw new SecurityException(
                    "Brak dostepu do spotkania"
            );
        }

        return token;
    }
}