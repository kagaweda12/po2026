package agh.chatanonim.model;

import java.util.UUID;

public class AnonymousParticipant {

    private final UUID meetingId;
    private final int anonymousId;
    private final String tokenHash;
    private boolean blocked;

    public AnonymousParticipant(UUID meetingId,
                                int anonymousId,
                                String tokenHash) {
        this.meetingId = meetingId;
        this.anonymousId = anonymousId;
        this.tokenHash = tokenHash;
        this.blocked = false;
    }
    public AnonymousParticipant(UUID meetingId,
                                int anonymousId,
                                String tokenHash,
                                boolean blocked) {
        this.meetingId = meetingId;
        this.anonymousId = anonymousId;
        this.tokenHash = tokenHash;
        this.blocked = blocked;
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
        return blocked;
    }

    public void block() {
        this.blocked = true;
    }
}