package agh.chatanonim.model;

import java.util.Objects;
import java.util.UUID;

public final class HostAccount {

    private final UUID id;
    private final String username;
    private final String passwordHash;
    private final boolean enabled;

    // Konstruktor konta prowadzacego
    public HostAccount(
            UUID id,
            String username,
            String passwordHash,
            boolean enabled) {

        this.id = Objects.requireNonNull(id);

        if (username == null ||
                !username.matches("[a-z0-9._-]{3,64}")) {

            throw new IllegalArgumentException(
                    "Nieprawidlowa nazwa uzytkownika"
            );
        }

        if (passwordHash == null || passwordHash.isBlank()) {

            throw new IllegalArgumentException(
                    "Brak hasha hasla"
            );
        }

        this.username = username;
        this.passwordHash = passwordHash;
        this.enabled = enabled;
    }

    public UUID getId() {
        return id;
    }

    public String getUsername() {
        return username;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public boolean isEnabled() {
        return enabled;
    }

    // Bezpieczne wyswietlanie obiektu
    @Override
    public String toString() {

        return "HostAccount{" +
                "id=" + id +
                ", enabled=" + enabled +
                '}';
    }
}