package agh.chatanonim.model;

import java.util.UUID;

public class Survey {

    private final UUID meetingId;
    private final int anonymousId;
    private Integer score;
    private String comment;
    private SurveyStatus status;

    public Survey(UUID meetingId, int anonymousId) {
        this.meetingId = meetingId;
        this.anonymousId = anonymousId;
        this.score = null;
        this.comment = null;
        this.status = SurveyStatus.PENDING;
    }
    public Survey(UUID meetingId,
                  int anonymousId,
                  Integer score,
                  String comment,
                  SurveyStatus status) {
        this.meetingId = meetingId;
        this.anonymousId = anonymousId;
        this.score = score;
        this.comment = comment;
        this.status = status;
    }

    public UUID getMeetingId() {
        return meetingId;
    }

    public int getAnonymousId() {
        return anonymousId;
    }

    public Integer getScore() {
        return score;
    }

    public String getComment() {
        return comment;
    }

    public SurveyStatus getStatus() {
        return status;
    }

    public void submit(Integer score, String comment) {

        if (status != SurveyStatus.PENDING) {
            throw new IllegalStateException(
                    "Ankieta została już rozliczona"
            );
        }

        if (score == null || score < 0 || score > 100) {
            throw new IllegalArgumentException(
                    "Ocena musi wynosić od 0 do 100"
            );
        }

        this.score = score;
        this.comment = comment;
        this.status = SurveyStatus.SUBMITTED;
    }

    public void skip() {

        if (status != SurveyStatus.PENDING) {
            throw new IllegalStateException(
                    "Ankieta została już rozliczona"
            );
        }

        this.status = SurveyStatus.SKIPPED;
    }
}