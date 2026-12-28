package agh.chatanonim.service;

import agh.chatanonim.model.AnonymousParticipant;
import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;
import agh.chatanonim.model.BlockReason;
import agh.chatanonim.event.ParticipantBlockedEvent;
import org.springframework.context.ApplicationEventPublisher;

import agh.chatanonim.repository.AnonymousParticipantRepository;
import agh.chatanonim.repository.MeetingRepository;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.util.UUID;

@Service
public class AnonymousParticipantService {

    private final AnonymousParticipantRepository participantRepository;
    private final MeetingRepository meetingRepository;
    private final TokenService tokenService;
    private final ApplicationEventPublisher eventPublisher;

    // Generator anonimowych identyfikatorow
    private final SecureRandom secureRandom = new SecureRandom();

    // Maksymalna liczba prob utworzenia uczestnika
    private static final int MAX_ATTEMPTS = 10;

    public AnonymousParticipantService(
            AnonymousParticipantRepository participantRepository,
            MeetingRepository meetingRepository,
            TokenService tokenService,
            ApplicationEventPublisher eventPublisher) {

        this.participantRepository = participantRepository;
        this.meetingRepository = meetingRepository;
        this.tokenService = tokenService;
        this.eventPublisher = eventPublisher;
    }

    // Tworzenie anonimowego uczestnika
    @Transactional
    String createParticipant(UUID meetingId) {

        Meeting meeting = meetingRepository
                .findByIdForUpdate(meetingId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Spotkanie nie istnieje"));

        if (meeting.getStatus() != MeetingStatus.REGISTRATION) {

            throw new IllegalStateException(
                    "Nie mozna dodac nowego uczestnika");
        }

        for (int i = 0; i < MAX_ATTEMPTS; i++) {

            // Losowanie anonimowego ID
            int anonymousId = generateAnonymousId();

            // Generowanie tokenu
            String token = tokenService.generateToken();

            // Obliczenie hasha tokenu
            String tokenHash = tokenService.hashToken(token);

            // Utworzenie obiektu uczestnika
            AnonymousParticipant participant =
                    new AnonymousParticipant(
                            meetingId,
                            anonymousId,
                            tokenHash);

            // Proba zapisu do bazy
            boolean saved =
                    participantRepository.saveIfAbsent(participant);

            if (saved) {
                return token;
            }
        }

        throw new IllegalStateException(
                "Nie udalo sie utworzyc anonimowego uczestnika");
    }

    // Generowanie anonimowego ID od 1000 do 9999
    private int generateAnonymousId() {

        return secureRandom.nextInt(9000) + 1000;
    }

    // Uwierzytelnienie uczestnika
    @Transactional(readOnly = true)
    public int authenticateParticipant(
            UUID meetingId, String token) {

        // Sprawdzenie formatu tokenu
        if (!tokenService.isValidTokenFormat(token)) {

            throw new SecurityException(
                    "Brak dostepu do spotkania");
        }

        // Sprawdzenie istnienia spotkania
        Meeting meeting = meetingRepository.findById(meetingId)
                .orElseThrow(() -> new SecurityException(
                        "Brak dostepu do spotkania"));

        // Dostep tylko podczas czatu lub ankiet
        if (meeting.getStatus() != MeetingStatus.CHAT
                && meeting.getStatus() != MeetingStatus.SURVEY) {

            throw new SecurityException(
                    "Brak dostepu do spotkania");
        }

        // Obliczenie hasha otrzymanego tokenu
        String tokenHash = tokenService.hashToken(token);

        // Wyszukanie uczestnika
        AnonymousParticipant participant =
                participantRepository.findByMeetingIdAndTokenHash(
                                meetingId, tokenHash)
                        .orElseThrow(() -> new SecurityException(
                                "Brak dostepu do spotkania"));

        // Sprawdzenie blokady
        if (participant.isBlocked()) {

            throw new SecurityException(
                    "Brak dostepu do spotkania");
        }

        // Zwracamy wylacznie anonimowe ID
        return participant.getAnonymousId();
    }

    // Reczne blokowanie uczestnika przez prowadzacego
    @Transactional
    public void blockParticipant(
            UUID meetingId,
            int anonymousId,
            UUID hostId) {

        if (meetingId == null || hostId == null
                || anonymousId <= 0) {

            throw new IllegalArgumentException(
                    "Nieprawidlowe dane wejsciowe"
            );
        }

        Meeting meeting = meetingRepository
                .findByIdForUpdate(meetingId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Spotkanie nie istnieje"
                ));

        // Sprawdzenie uprawnien prowadzacego
        if (!meeting.getHostId().equals(hostId)) {

            throw new SecurityException(
                    "Brak uprawnien do blokowania uczestnikow"
            );
        }

        blockParticipantInternal(
                meeting, anonymousId, BlockReason.MANUAL
        );
    }
    // Automatyczne blokowanie uczestnika za spam
    @Transactional
    void blockParticipantForSpam(
            UUID meetingId,
            int anonymousId) {

        if (meetingId == null || anonymousId <= 0) {

            throw new IllegalArgumentException(
                    "Nieprawidlowe dane uczestnika"
            );
        }

        Meeting meeting = meetingRepository
                .findByIdForUpdate(meetingId)
                .orElseThrow(() -> new IllegalArgumentException(
                        "Spotkanie nie istnieje"
                ));

        blockParticipantInternal(
                meeting, anonymousId, BlockReason.SPAM
        );
    }
    // Wspolna logika blokowania uczestnika
    private void blockParticipantInternal(
            Meeting meeting,
            int anonymousId,
            BlockReason reason) {

        // Sprawdzenie statusu spotkania
        if (meeting.getStatus() != MeetingStatus.CHAT) {

            throw new IllegalStateException(
                    "Blokowanie jest mozliwe tylko podczas czatu"
            );
        }

        // Sprawdzenie istnienia uczestnika
        participantRepository
                .findByMeetingIdAndAnonymousId(
                        meeting.getId(), anonymousId
                )
                .orElseThrow(() -> new IllegalArgumentException(
                        "Uczestnik nie istnieje"
                ));

        // Zapisanie blokady wraz z przyczyna
        participantRepository.blockParticipant(
                meeting.getId(),
                anonymousId,
                reason
        );
        // Powiadomienie o zablokowaniu uczestnika
        eventPublisher.publishEvent(
                new ParticipantBlockedEvent(
                        meeting.getId(),
                        anonymousId
                )
        );
    }
}