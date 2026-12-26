package agh.chatanonim.model;

// Przyczyny zablokowania uczestnika
public enum BlockReason {

    MANUAL,  // Blokada przez prowadzacego
    SPAM,    // Automatyczna blokada za spam
    UNKNOWN  // Nieznana przyczyna starszej blokady
}