package agh.chatanonim.service;

import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;
import agh.chatanonim.repository.MeetingRepository;
import agh.chatanonim.repository.SurveyRepository;
import agh.chatanonim.event.ChatEndedEvent;
import org.springframework.context.ApplicationEventPublisher;


import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class MeetingService {

    private final MeetingRepository meetingRepository;
    private final SurveyRepository surveyRepository;
    private final ApplicationEventPublisher eventPublisher;

    // Konstruktor
    public MeetingService(
            MeetingRepository meetingRepository,
            SurveyRepository surveyRepository,
            ApplicationEventPublisher eventPublisher) {

        this.meetingRepository = meetingRepository;
        this.surveyRepository = surveyRepository;
        this.eventPublisher = eventPublisher;
    }

    // Tworzenie nowego spotkania
    public Meeting createMeeting(String name, UUID hostId) {

        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException(
                    "Nazwa spotkania nie moze byc pusta");
        }

        if (hostId == null) {
            throw new IllegalArgumentException(
                    "Brak identyfikatora prowadzacego");
        }

        Meeting meeting = new Meeting(name.trim(), hostId);

        meetingRepository.save(meeting);

        return meeting;
    }

    // Pobieranie spotkania po ID
    public Meeting getMeetingById(UUID meetingId) {

        return meetingRepository.findById(meetingId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Spotkanie nie istnieje"));
    }

    // Pobranie wlasnego spotkania przez prowadzacego
    public Meeting getMeetingForHost(
            UUID meetingId,
            UUID hostId) {

        if (meetingId == null) {
            throw new IllegalArgumentException(
                    "Brak identyfikatora spotkania"
            );
        }

        if (hostId == null) {
            throw new SecurityException(
                    "Brak dostepu do spotkania"
            );
        }

        return meetingRepository
                .findByIdAndHostId(meetingId, hostId)
                .orElseThrow(() -> new SecurityException(
                        "Brak dostepu do spotkania"
                ));
    }

    // Pobieranie spotkan prowadzacego
    public List<Meeting> getMeetingsByHostId(UUID hostId) {

        if (hostId == null) {
            throw new IllegalArgumentException(
                    "Brak identyfikatora prowadzacego");
        }

        return meetingRepository.findByHostId(hostId);
    }

    // Sprawdzenie uprawnien prowadzacego
    public void validateHost(UUID meetingId, UUID hostId) {

        Meeting meeting = getMeetingById(meetingId);

        if (!meeting.getHostId().equals(hostId)) {
            throw new SecurityException(
                    "Brak uprawnien do tego spotkania");
        }
    }

    // Kontrolowana zmiana statusu spotkania
    @Transactional
    void changeStatus(UUID meetingId, UUID hostId,
                      MeetingStatus newStatus) {

        Meeting meeting = getMeetingById(meetingId);

        if (!meeting.getHostId().equals(hostId)) {
            throw new SecurityException(
                    "Brak uprawnien do tego spotkania");
        }

        MeetingStatus currentStatus = meeting.getStatus();

        boolean correctChange = switch (currentStatus) {

            case REGISTRATION -> false;

            case CHAT ->
                    newStatus == MeetingStatus.SURVEY;

            case SURVEY ->
                    newStatus == MeetingStatus.FINISHED;

            case FINISHED -> false;
        };

        if (!correctChange) {
            throw new IllegalStateException(
                    "Niedozwolona zmiana statusu spotkania");
        }

        boolean updated = meetingRepository.updateStatusIfCurrent(
                meetingId, currentStatus, newStatus);

        if (!updated) {
            throw new IllegalStateException(
                    "Status spotkania zostal juz zmieniony");
        }
    }
    // Zakonczenie czatu i utworzenie ankiet
    @Transactional
    public void endChat(UUID meetingId, UUID hostId) {

        // Sprawdzenie danych wejsciowych
        if (meetingId == null || hostId == null) {

            throw new IllegalArgumentException(
                    "Brak identyfikatora spotkania lub prowadzacego"
            );
        }

        // Kontrolowana zmiana statusu spotkania
        changeStatus(
                meetingId,
                hostId,
                MeetingStatus.SURVEY
        );

        // Utworzenie ankiet dla aktywnych uczestnikow
        surveyRepository.createSurveysForMeeting(meetingId);

        // Powiadomienie o zakonczeniu czatu
        eventPublisher.publishEvent(
                new ChatEndedEvent(meetingId)
        );
    }
}