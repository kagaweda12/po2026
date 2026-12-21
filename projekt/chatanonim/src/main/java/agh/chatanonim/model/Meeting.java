package agh.chatanonim.model;

import java.util.UUID;

public class Meeting {

    private final UUID id;
    private final String name;
    private final UUID hostId;
    private MeetingStatus status;

    public Meeting(String name, UUID hostId) {
        this.id = UUID.randomUUID();
        this.name = name;
        this.hostId = hostId;
        this.status = MeetingStatus.REGISTRATION;
    }

    public Meeting(UUID id, String name, UUID hostId, MeetingStatus status) {
        this.id = id;
        this.name = name;
        this.hostId = hostId;
        this.status = status;
    }

    public UUID getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public UUID getHostId() {
        return hostId;
    }

    public MeetingStatus getStatus() {
        return status;
    }

    public void setStatus(MeetingStatus status) {
        this.status = status;
    }
}