package agh.chatanonim.model;

import java.util.UUID;

public class AnonymousParticipant {

    private final UUID meetingId;
    private final int anonymousId;
    private final String tokenHash;
    private BlockReason blockReason;

    // Utworzenie nowego uczestnika
    public AnonymousParticipant(
            UUID meetingId,
            int anonymousId,
            String tokenHash) {

        this(meetingId, anonymousId, tokenHash, null);
    }

    // Odtworzenie uczestnika z bazy danych
    public AnonymousParticipant(
            UUID meetingId,
            int anonymousId,
            String tokenHash,
            BlockReason blockReason) {

        this.meetingId = meetingId;
        this.anonymousId = anonymousId;
        this.tokenHash = tokenHash;
        this.blockReason = blockReason;
    }

    public UUID getMeetingId() {
        return meetingId;
    }

    public int getAnonymousId() {
        return anonymousId;
    }

    public String getTokenHash() {
        return tokenHash;
    }

    public boolean isBlocked() {
        return blockReason != null;
    }

    public BlockReason getBlockReason() {
        return blockReason;
    }

    // Reczne blokowanie uczestnika
    public void block() {

        if (!isBlocked()) {
            this.blockReason = BlockReason.MANUAL;
        }
    }
}