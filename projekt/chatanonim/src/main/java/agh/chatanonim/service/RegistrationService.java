package agh.chatanonim.service;

import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;
import agh.chatanonim.model.Registration;
import agh.chatanonim.model.RegistrationStatus;

import agh.chatanonim.repository.MeetingRepository;
import agh.chatanonim.repository.RegistrationRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Locale;
import java.util.UUID;

@Service
public class RegistrationService {

    private final RegistrationRepository registrationRepository;
    private final MeetingRepository meetingRepository;
    private final MeetingService meetingService;

    // Konstruktor
    public RegistrationService(
            RegistrationRepository registrationRepository,
            MeetingRepository meetingRepository,
            MeetingService meetingService) {

        this.registrationRepository = registrationRepository;
        this.meetingRepository = meetingRepository;
        this.meetingService = meetingService;
    }

    // Rejestracja nowego uczestnika
    @Transactional
    public Registration register(UUID meetingId, String email) {

        String correctEmail = validateEmail(email);

        checkRegistrationOpen(meetingId);

        if (registrationRepository.existsByMeetingIdAndEmail(
                meetingId, correctEmail)) {

            throw new IllegalStateException(
                    "Uczestnik jest juz zarejestrowany");
        }

        Registration registration =
                new Registration(meetingId, correctEmail);

        registrationRepository.save(registration);

        return registration;
    }

    // Pobieranie listy zgloszen przez prowadzacego
    @Transactional
    public List<Registration> getRegistrations(
            UUID meetingId, UUID hostId) {

        checkRegistrationOpen(meetingId);

        meetingService.validateHost(meetingId, hostId);

        return registrationRepository.findByMeetingId(meetingId);
    }

    // Akceptacja uczestnika
    @Transactional
    public void acceptRegistration(
            UUID meetingId, UUID registrationId, UUID hostId) {

        changeRegistrationStatus(
                meetingId,
                registrationId,
                hostId,
                RegistrationStatus.ACCEPTED);
    }

    // Odrzucenie uczestnika
    @Transactional
    public void rejectRegistration(
            UUID meetingId, UUID registrationId, UUID hostId) {

        changeRegistrationStatus(
                meetingId,
                registrationId,
                hostId,
                RegistrationStatus.REJECTED);
    }

    // Wspolna metoda zmiany statusu rejestracji
    private void changeRegistrationStatus(
            UUID meetingId,
            UUID registrationId,
            UUID hostId,
            RegistrationStatus newStatus) {

        checkRegistrationOpen(meetingId);

        meetingService.validateHost(meetingId, hostId);

        Registration registration =
                registrationRepository.findById(registrationId)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Rejestracja nie istnieje"));

        // Sprawdzenie przynaleznosci do spotkania
        if (!registration.getMeetingId().equals(meetingId)) {

            throw new IllegalArgumentException(
                    "Rejestracja nie nalezy do tego spotkania");
        }

        // Decyzje mozna podjac tylko dla oczekujacego zgloszenia
        if (registration.getStatus() != RegistrationStatus.PENDING) {

            throw new IllegalStateException(
                    "Zgloszenie zostalo juz rozpatrzone");
        }

        registrationRepository.updateStatus(
                registrationId, newStatus);
    }

    // Sprawdzenie poprawnosci adresu email
    private String validateEmail(String email) {

        if (email == null || email.isBlank()) {

            throw new IllegalArgumentException(
                    "Adres email nie moze byc pusty");
        }

        String correctEmail =
                email.trim().toLowerCase(Locale.ROOT);

        String regex =
                "^[^@\\s]+@(student\\.agh\\.edu\\.pl|agh\\.edu\\.pl)$";

        if (!correctEmail.matches(regex)) {

            throw new IllegalArgumentException(
                    "Wymagany jest adres email w domenie AGH");
        }

        return correctEmail;
    }

    // Sprawdzenie czy rejestracja jest nadal otwarta
    private void checkRegistrationOpen(UUID meetingId) {

        Meeting meeting =
                meetingRepository.findByIdForUpdate(meetingId)
                        .orElseThrow(() ->
                                new IllegalArgumentException(
                                        "Spotkanie nie istnieje"));

        if (meeting.getStatus() != MeetingStatus.REGISTRATION) {

            throw new IllegalStateException(
                    "Rejestracja jest zamknieta");
        }
    }
}