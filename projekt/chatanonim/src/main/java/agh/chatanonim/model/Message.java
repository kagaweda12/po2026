package agh.chatanonim.model;

import java.util.UUID;

public class Message {

    private final UUID id;
    private final UUID meetingId;
    private final Integer authorId;
    private final UUID replyToId;
    private final String text;

    public Message(UUID meetingId,
                   Integer authorId,
                   UUID replyToId,
                   String text) {
        this.id = UUID.randomUUID();
        this.meetingId = meetingId;
        this.authorId = authorId;
        this.replyToId = replyToId;
        this.text = text;
    }
    public Message(UUID id,
                   UUID meetingId,
                   Integer authorId,
                   UUID replyToId,
                   String text) {
        this.id = id;
        this.meetingId = meetingId;
        this.authorId = authorId;
        this.replyToId = replyToId;
        this.text = text;
    }
    public UUID getId() {
        return id;
    }

    public UUID getMeetingId() {
        return meetingId;
    }

    public Integer getAuthorId() {
        return authorId;
    }

    public UUID getReplyToId() {
        return replyToId;
    }

    public String getText() {
        return text;
    }

    public boolean isHostMessage() {
        return authorId == null;
    }
}