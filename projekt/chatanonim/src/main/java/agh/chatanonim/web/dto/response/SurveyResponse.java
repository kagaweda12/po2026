package agh.chatanonim.web.dto.response;

import agh.chatanonim.model.Survey;
import agh.chatanonim.model.SurveyStatus;

import java.util.Objects;
import java.util.UUID;

// Wlasna ankieta uczestnika
public record SurveyResponse(

        UUID meetingId,
        SurveyStatus status,
        Integer score,
        String comment

) {

    public static SurveyResponse from(Survey survey) {

        Objects.requireNonNull(survey);

        return new SurveyResponse(
                survey.getMeetingId(),
                survey.getStatus(),
                survey.getScore(),
                survey.getComment()
        );
    }
}