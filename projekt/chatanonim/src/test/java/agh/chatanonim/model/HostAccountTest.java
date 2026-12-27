package agh.chatanonim.model;

import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class HostAccountTest {

    // 1. Ochrona danych uwierzytelniajacych
    @Test
    void shouldNotExposeCredentialsInToString() {

        HostAccount account = new HostAccount(
                UUID.randomUUID(),
                "test_host",
                "secret_password_hash",
                true
        );

        String result = account.toString();

        assertFalse(result.contains("secret_password_hash"));
        assertFalse(result.contains("test_host"));
    }

    // 2. Odrzucenie nieprawidlowego loginu
    @Test
    void shouldRejectInvalidUsername() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new HostAccount(
                        UUID.randomUUID(),
                        "Admin !",
                        "test_hash",
                        true
                )
        );
    }

    // 3. Odrzucenie pustego hasha hasla
    @Test
    void shouldRejectBlankPasswordHash() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new HostAccount(
                        UUID.randomUUID(),
                        "test_host",
                        "   ",
                        true
                )
        );
    }
}