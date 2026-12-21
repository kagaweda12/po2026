package agh.chatanonim.model;

import java.util.UUID;

public class Registration {

    private final UUID id;
    private final UUID meetingId;
    private final String email;
    private RegistrationStatus status;

    public Registration(UUID meetingId, String email) {
        this.id = UUID.randomUUID();
        this.meetingId = meetingId;
        this.email = email;
        this.status = RegistrationStatus.PENDING;
    }
    public Registration(UUID id, UUID meetingId, String email, RegistrationStatus status) {
        this.id = id;
        this.meetingId = meetingId;
        this.email = email;
        this.status = status;
    }

    public UUID getId() {
        return id;
    }

    public UUID getMeetingId() {
        return meetingId;
    }

    public String getEmail() {
        return email;
    }

    public RegistrationStatus getStatus() {
        return status;
    }

    public void setStatus(RegistrationStatus status) {
        this.status = status;
    }
}