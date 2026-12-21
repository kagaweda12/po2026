package agh.chatanonim.model;

import java.util.UUID;
import java.util.List;

public class MeetingReport {

    private final UUID meetingId;
    private final List<Message> messages;
    private final Double averageScore;
    private final int submittedCount;
    private final int skippedCount;

    public MeetingReport(UUID meetingId,
                         List<Message> messages,
                         Double averageScore,
                         int submittedCount,
                         int skippedCount) {

        this.meetingId = meetingId;
        this.messages = List.copyOf(messages);
        this.averageScore = averageScore;
        this.submittedCount = submittedCount;
        this.skippedCount = skippedCount;
    }

    public UUID getMeetingId() {
        return meetingId;
    }

    public List<Message> getMessages() {
        return messages;
    }

    public Double getAverageScore() {
        return averageScore;
    }

    public int getSubmittedCount() {
        return submittedCount;
    }

    public int getSkippedCount() {
        return skippedCount;
    }
}