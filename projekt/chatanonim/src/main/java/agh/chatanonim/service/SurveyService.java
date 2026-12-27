package agh.chatanonim.service;

import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;
import agh.chatanonim.model.Survey;
import agh.chatanonim.model.SurveyStatus;

import agh.chatanonim.repository.MeetingRepository;
import agh.chatanonim.repository.SurveyRepository;

import agh.chatanonim.web.dto.response.SurveyProgressResponse;
import agh.chatanonim.web.dto.response.SurveyResultsResponse;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Service
public class SurveyService {

    private static final int MAX_COMMENT_LENGTH = 2000;

    private final SurveyRepository surveyRepository;
    private final MeetingRepository meetingRepository;
    private final AnonymousParticipantService participantService;
    private final MeetingService meetingService;

    // Konstruktor
    public SurveyService(
            SurveyRepository surveyRepository,
            MeetingRepository meetingRepository,
            AnonymousParticipantService participantService,
            MeetingService meetingService) {

        this.surveyRepository = surveyRepository;
        this.meetingRepository = meetingRepository;
        this.participantService = participantService;
        this.meetingService = meetingService;
    }

    // Pobranie wlasnej ankiety uczestnika
    @Transactional
    public Survey getSurvey(UUID meetingId, String token) {

        return getParticipantSurvey(meetingId, token);
    }

    // Wypelnienie ankiety
    @Transactional
    public Survey submitSurvey(
            UUID meetingId,
            String token,
            Integer score,
            String comment) {


        Survey survey = getParticipantSurvey(
                meetingId,
                token
        );

        String validComment = validateComment(comment);

        // Model sprawdza ocene i status ankiety
        survey.submit(score, validComment);

        boolean updated = surveyRepository.update(survey);

        if (!updated) {

            throw new IllegalStateException(
                    "Ankieta zostala juz rozliczona"
            );
        }

        return survey;
    }

    // Pominiecie ankiety
    @Transactional
    public Survey skipSurvey(UUID meetingId, String token) {

        Survey survey = getParticipantSurvey(
                meetingId,
                token
        );

        survey.skip();

        boolean updated = surveyRepository.update(survey);

        if (!updated) {

            throw new IllegalStateException(
                    "Ankieta zostala juz rozliczona"
            );
        }

        return survey;
    }

    // Pobranie postepu ankiety przez prowadzacego
    @Transactional
    public SurveyProgressResponse getSurveyProgress(
            UUID meetingId,
            UUID hostId) {

        Meeting meeting = getMeetingForShare(meetingId);

        validateHost(meeting, hostId);

        if (meeting.getStatus() != MeetingStatus.SURVEY) {

            throw new IllegalStateException(
                    "Ankieta nie jest aktywna"
            );
        }

        List<Survey> surveys =
                surveyRepository.findByMeetingId(meetingId);

        int submitted = 0;
        int skipped = 0;
        int pending = 0;

        for (Survey survey : surveys) {

            switch (survey.getStatus()) {

                case SUBMITTED -> submitted++;

                case SKIPPED -> skipped++;

                case PENDING -> pending++;
            }
        }

        return new SurveyProgressResponse(
                meetingId,
                surveys.size(),
                submitted,
                skipped,
                pending
        );
    }

    // Pobranie zbiorczych wynikow ankiety
    @Transactional
    public SurveyResultsResponse getSurveyResults(
            UUID meetingId,
            UUID hostId) {

        Meeting meeting = getMeetingForShare(meetingId);

        validateHost(meeting, hostId);

        // Wyniki dostepne podczas ankiety lub po jej zakonczeniu
        if (meeting.getStatus() != MeetingStatus.SURVEY
                && meeting.getStatus() != MeetingStatus.FINISHED) {

            throw new IllegalStateException(
                    "Wyniki ankiety nie sa jeszcze dostepne"
            );
        }

        // Ochrona anonimowosci podczas glosowania
        if (meeting.getStatus() == MeetingStatus.SURVEY
                && !surveyRepository.areAllSurveysCompleted(meetingId)) {

            throw new IllegalStateException(
                    "Ankieta nie zostala jeszcze zakonczona"
            );
        }

        List<Survey> surveys =
                surveyRepository.findByMeetingId(meetingId);

        int submitted = 0;
        long scoreSum = 0;

        List<String> comments = new ArrayList<>();

        for (Survey survey : surveys) {

            if (survey.getStatus() == SurveyStatus.SUBMITTED) {

                submitted++;

                scoreSum += survey.getScore();

                String comment = survey.getComment();

                if (comment != null && !comment.isBlank()) {

                    comments.add(comment);
                }
            }
        }

        // Obliczenie sredniej ocen
        Double averageScore = null;

        if (submitted > 0) {

            averageScore = Math.round(
                    (double) scoreSum / submitted * 100.0
            ) / 100.0;
        }

        // Losowa kolejnosc komentarzy
        Collections.shuffle(comments);

        return new SurveyResultsResponse(
                meetingId,
                submitted,
                averageScore,
                comments
        );
    }

    // Zakonczenie spotkania przez prowadzacego
    @Transactional
    public void finishMeeting(UUID meetingId, UUID hostId) {

        Meeting meeting = meetingRepository
                .findByIdForUpdate(meetingId)
                .orElseThrow(() -> new SecurityException(
                        "Brak dostepu do spotkania"
                ));

        validateHost(meeting, hostId);

        if (meeting.getStatus() != MeetingStatus.SURVEY) {

            throw new IllegalStateException(
                    "Spotkanie nie jest w fazie ankiety"
            );
        }

        meetingService.changeStatus(
                meetingId,
                hostId,
                MeetingStatus.FINISHED
        );
    }

    // Pobranie spotkania z blokada wspoldzielona
    private Meeting getMeetingForShare(UUID meetingId) {

        if (meetingId == null) {

            throw new IllegalArgumentException(
                    "Brak identyfikatora spotkania"
            );
        }

        return meetingRepository
                .findByIdForShare(meetingId)
                .orElseThrow(() -> new SecurityException(
                        "Brak dostepu do spotkania"
                ));
    }

    // Sprawdzenie aktywnosci ankiety
    private Meeting getActiveSurveyMeeting(UUID meetingId) {

        Meeting meeting = getMeetingForShare(meetingId);

        if (meeting.getStatus() != MeetingStatus.SURVEY) {

            throw new IllegalStateException(
                    "Ankieta nie jest aktywna"
            );
        }

        return meeting;
    }

    // Uwierzytelnienie i pobranie ankiety uczestnika
    private Survey getParticipantSurvey(
            UUID meetingId,
            String token) {

        // Zablokowanie spotkania na czas operacji
        Meeting meeting = getMeetingForShare(meetingId);

        // Weryfikacja tokenu i blokady uczestnika
        int anonymousId = participantService
                .authenticateParticipant(meetingId, token);

        // Sprawdzenie aktywnosci ankiety
        if (meeting.getStatus() != MeetingStatus.SURVEY) {

            throw new IllegalStateException(
                    "Ankieta nie jest aktywna"
            );
        }

        return surveyRepository
                .findByMeetingIdAndAnonymousId(
                        meetingId,
                        anonymousId
                )
                .orElseThrow(() -> new SecurityException(
                        "Brak dostepu do ankiety"
                ));
    }

    // Sprawdzenie wlasciciela spotkania
    private void validateHost(Meeting meeting, UUID hostId) {

        if (hostId == null
                || !meeting.getHostId().equals(hostId)) {

            throw new SecurityException(
                    "Brak uprawnien do spotkania"
            );
        }
    }

    // Walidacja opcjonalnego komentarza
    private String validateComment(String comment) {

        if (comment == null || comment.isBlank()) {
            return null;
        }

        if (comment.length() > MAX_COMMENT_LENGTH) {

            throw new IllegalArgumentException(
                    "Komentarz jest za dlugi"
            );
        }

        return comment.strip();
    }
}