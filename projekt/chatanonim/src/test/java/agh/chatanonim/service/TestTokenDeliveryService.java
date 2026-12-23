package agh.chatanonim.service;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class TestTokenDeliveryService implements TokenDeliveryService {

    private final List<SentToken> sentTokens = new ArrayList<>();

    private int attempts = 0;
    private int failureAtAttempt = -1;

    @Override
    public synchronized void sendToken(String email, UUID meetingId, String token) {

        attempts++;

        if (attempts == failureAtAttempt) {
            throw new TokenDeliveryException(
                    "Nie udało się wysłać tokenu dostępu."
            );
        }

        sentTokens.add(new SentToken(email, meetingId, token));
    }

    public synchronized List<SentToken> getSentTokens() {
        return List.copyOf(sentTokens);
    }

    public synchronized void failAtAttempt(int attempt) {
        this.failureAtAttempt = attempt;
    }

    public synchronized void reset() {
        sentTokens.clear();
        attempts = 0;
        failureAtAttempt = -1;
    }

    public record SentToken(String email, UUID meetingId, String token) {
    } // specialny rodzaj klasy w java do przechowania danych
}