package agh.chatanonim.tools;

import agh.chatanonim.config.PasswordConfig;

import org.springframework.security.crypto.password.PasswordEncoder;

import java.io.Console;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

public class PasswordHashGenerator {

    public static void main(String[] args) {

        Console console = System.console();

        if (console == null) {
            System.out.println(
                    "Uruchom generator w terminalu systemowym"
            );
            return;
        }

        PasswordEncoder encoder =
                new PasswordConfig().passwordEncoder();

        // Bezpieczne pobranie hasla
        char[] password = console.readPassword(
                "Podaj haslo prowadzacego: "
        );

        if (password == null) {
            return;
        }

        char[] confirmation = null;

        try {

            confirmation = console.readPassword(
                    "Powtorz haslo: "
            );

            if (!Arrays.equals(password, confirmation)) {

                System.out.println("Hasla nie sa identyczne");
                return;
            }

            String value = new String(password);

            // Sprawdzenie dlugosci hasla
            if (value.isBlank() || value.length() < 12) {

                System.out.println(
                        "Haslo musi miec minimum 12 znakow"
                );
                return;
            }

            // Ograniczenie algorytmu BCrypt
            if (value.getBytes(StandardCharsets.UTF_8).length > 72) {

                System.out.println(
                        "Haslo przekracza limit 72 bajtow"
                );
                return;
            }

            // Generowanie hasha
            String hash = encoder.encode(value);

            // Kontrola poprawnosci
            if (!encoder.matches(value, hash)) {

                System.out.println("Blad generowania hasha");
                return;
            }

            System.out.println("Wygenerowany hash BCrypt:");
            System.out.println(hash);

        } finally {

            // Wyczyszczenie tablic z haslem
            Arrays.fill(password, '\0');

            if (confirmation != null) {
                Arrays.fill(confirmation, '\0');
            }
        }
    }
}