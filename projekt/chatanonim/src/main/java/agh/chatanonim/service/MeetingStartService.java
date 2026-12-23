package agh.chatanonim.service;

import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;
import agh.chatanonim.model.Registration;
import agh.chatanonim.model.RegistrationStatus;
import agh.chatanonim.repository.MeetingRepository;
import agh.chatanonim.repository.RegistrationRepository;

import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

@Service
public class MeetingStartService {

    private final MeetingRepository meetingRepository;
    private final RegistrationRepository registrationRepository;
    private final AnonymousParticipantService anonymousParticipantService;
    private final ObjectProvider<TokenDeliveryService> deliveryProvider;

    private final SecureRandom random = new SecureRandom();

    public MeetingStartService(
            MeetingRepository meetingRepository,
            RegistrationRepository registrationRepository,
            AnonymousParticipantService anonymousParticipantService,
            ObjectProvider<TokenDeliveryService> deliveryProvider) {

        this.meetingRepository = meetingRepository;
        this.registrationRepository = registrationRepository;
        this.anonymousParticipantService = anonymousParticipantService;
        this.deliveryProvider = deliveryProvider;
    }

    @Transactional
    public void startMeeting(UUID meetingId, UUID hostId) {

        // Sprawdzenie danych wejściowych
        if (meetingId == null || hostId == null) {
            throw new IllegalArgumentException(
                    "Identyfikatory nie mogą być puste."
            );
        }

        // Pobranie i zablokowanie spotkania
        Meeting meeting = meetingRepository.findByIdForUpdate(meetingId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Spotkanie nie istnieje."
                ));

        // Sprawdzenie uprawnień prowadzącego
        if (!meeting.getHostId().equals(hostId)) {
            throw new SecurityException(
                    "Tylko prowadzący może rozpocząć spotkanie."
            );
        }

        // Sprawdzenie statusu spotkania
        if (meeting.getStatus() != MeetingStatus.REGISTRATION) {
            throw new IllegalStateException(
                    "Spotkanie nie jest w fazie rejestracji."
            );
        }

        // Pobranie zaakceptowanych zgłoszeń
        List<Registration> acceptedRegistrations = new ArrayList<>(
                registrationRepository.findByMeetingIdAndStatus(
                        meetingId, RegistrationStatus.ACCEPTED
                )
        );

        // Sprawdzenie liczby uczestników
        if (acceptedRegistrations.isEmpty()) {
            throw new IllegalStateException(
                    "Brak zaakceptowanych uczestników."
            );
        }

        // Sprawdzenie dostępności mechanizmu wysyłania
        TokenDeliveryService tokenDeliveryService =
                deliveryProvider.getIfAvailable();

        if (tokenDeliveryService == null) {
            throw new TokenDeliveryException(
                    "Mechanizm wysyłania tokenów jest niedostępny."
            );
        }

        // Losowa kolejność uczestników
        Collections.shuffle(acceptedRegistrations, random);

        // Tworzenie anonimowych uczestników i wysyłanie tokenów
        for (Registration registration : acceptedRegistrations) {

            String token = anonymousParticipantService
                    .createParticipant(meetingId);

            tokenDeliveryService.sendToken(
                    registration.getEmail(),
                    meetingId,
                    token
            );
        }

        // Usunięcie wszystkich zgłoszeń dotyczących spotkania
        registrationRepository.deleteByMeetingId(meetingId);

        // Rozpoczęcie czatu
        meetingRepository.updateStatus(
                meetingId, MeetingStatus.CHAT
        );
    }
}