package agh.chatanonim.service;

import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;
import agh.chatanonim.model.Registration;
import agh.chatanonim.model.RegistrationStatus;
import agh.chatanonim.repository.AnonymousParticipantRepository;
import agh.chatanonim.repository.MeetingRepository;
import agh.chatanonim.repository.RegistrationRepository;


import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
@Import(MeetingStartServiceTest.TestConfig.class)
class MeetingStartServiceTest {

    @Autowired
    private MeetingStartService meetingStartService;

    @Autowired
    private MeetingRepository meetingRepository;

    @Autowired
    private RegistrationRepository registrationRepository;

    @Autowired
    private AnonymousParticipantRepository anonymousParticipantRepository;

    @Autowired
    private TestTokenDeliveryService tokenDeliveryService;

    @Autowired
    private PlatformTransactionManager transactionManager;

    @Autowired
    private RegistrationService registrationService;

    @Autowired
    private AnonymousParticipantService participantService;

    private UUID hostId;
    private Meeting meeting;
    //poinformowanie springa ze korzysta z symulatora poczty
    @TestConfiguration
    static class TestConfig {

        @Bean
        @Primary
        TestTokenDeliveryService tokenDeliveryService() {
            return new TestTokenDeliveryService();
        }
    }

    @BeforeEach
    void setUp() {

        tokenDeliveryService.reset();

        hostId = UUID.randomUUID();

        meeting = new Meeting("Spotkanie testowe", hostId);

        meetingRepository.save(meeting);
    }

    private void addAcceptedRegistration(String email) {

        Registration registration = new Registration(
                meeting.getId(), email
        );

        registrationRepository.save(registration);

        registrationRepository.updateStatus(
                registration.getId(),
                RegistrationStatus.ACCEPTED
        );
    }

    @Test
    void shouldStartMeetingSuccessfully() {

        addAcceptedRegistration("student1@student.agh.edu.pl");

        meetingStartService.startMeeting(
                meeting.getId(), hostId
        );

        Meeting updatedMeeting = meetingRepository
                .findById(meeting.getId())
                .orElseThrow();

        assertEquals(
                MeetingStatus.CHAT,
                updatedMeeting.getStatus()
        );
    }

    @Test
    void shouldDeleteAllRegistrationsAfterMeetingStarts() {

        addAcceptedRegistration("student1@student.agh.edu.pl");

        Registration pending = new Registration(
                meeting.getId(),
                "student2@student.agh.edu.pl"
        );

        registrationRepository.save(pending);

        Registration rejected = new Registration(
                meeting.getId(),
                "student3@student.agh.edu.pl"
        );

        registrationRepository.save(rejected);

        registrationRepository.updateStatus(
                rejected.getId(),
                RegistrationStatus.REJECTED
        );

        meetingStartService.startMeeting(
                meeting.getId(), hostId
        );

        assertTrue(registrationRepository
                .findByMeetingId(meeting.getId())
                .isEmpty());
    }

    @Test
    void shouldCreateAnonymousParticipants() {

        addAcceptedRegistration("student1@student.agh.edu.pl");
        addAcceptedRegistration("student2@student.agh.edu.pl");

        meetingStartService.startMeeting(
                meeting.getId(), hostId
        );

        assertEquals(
                2,
                anonymousParticipantRepository
                        .findByMeetingId(meeting.getId())
                        .size()
        );
    }

    @Test
    void shouldSendDifferentTokensToParticipants() {

        addAcceptedRegistration("student1@student.agh.edu.pl");
        addAcceptedRegistration("student2@student.agh.edu.pl");

        meetingStartService.startMeeting(
                meeting.getId(), hostId
        );

        var sentTokens = tokenDeliveryService.getSentTokens();

        assertEquals(2, sentTokens.size());

        assertNotEquals(
                sentTokens.getFirst().token(),
                sentTokens.get(1).token()
        );

        assertNotEquals(
                sentTokens.getFirst().email(),
                sentTokens.get(1).email()
        );

        assertEquals(meeting.getId(), sentTokens.getFirst().meetingId());
        assertEquals(meeting.getId(), sentTokens.get(1).meetingId());
    }

    @Test
    void shouldSendTokensOnlyToAcceptedParticipants() {

        addAcceptedRegistration("student1@student.agh.edu.pl");

        Registration pending = new Registration(
                meeting.getId(),
                "student2@student.agh.edu.pl"
        );

        registrationRepository.save(pending);

        Registration rejected = new Registration(
                meeting.getId(),
                "student3@student.agh.edu.pl"
        );

        registrationRepository.save(rejected);

        registrationRepository.updateStatus(
                rejected.getId(),
                RegistrationStatus.REJECTED
        );

        meetingStartService.startMeeting(
                meeting.getId(), hostId
        );

        assertEquals(
                1,
                tokenDeliveryService.getSentTokens().size()
        );

        assertEquals(
                "student1@student.agh.edu.pl",
                tokenDeliveryService.getSentTokens().getFirst().email()
        );

        assertEquals(
                1,
                anonymousParticipantRepository
                        .findByMeetingId(meeting.getId())
                        .size()
        );
    }
    @Test
    //rozpoczecie spotkania przez obca osobe
    void shouldNotAllowAnotherHostToStartMeeting() {

        addAcceptedRegistration("student1@student.agh.edu.pl");

        UUID anotherHostId = UUID.randomUUID();

        assertThrows(SecurityException.class, () ->
                meetingStartService.startMeeting(
                        meeting.getId(), anotherHostId
                )
        );

        assertTrue(tokenDeliveryService.getSentTokens().isEmpty());

        assertEquals(
                1,
                registrationRepository
                        .findByMeetingId(meeting.getId()).size()
        );

        assertEquals(
                MeetingStatus.REGISTRATION,
                meetingRepository.findById(meeting.getId())
                        .orElseThrow().getStatus()
        );
    }
    // proba rozpoczecia nieistniejeacego spotkania
    @Test
    void shouldNotStartNonExistingMeeting() {

        UUID nonExistingMeetingId = UUID.randomUUID();

        assertThrows(IllegalArgumentException.class, () ->
                meetingStartService.startMeeting(
                        nonExistingMeetingId, hostId
                )
        );

        assertTrue(tokenDeliveryService.getSentTokens().isEmpty());
    }
    @Test
    //proba ponownego rozpoczecia spotkania
    void shouldNotStartMeetingTwice() {

        addAcceptedRegistration("student1@student.agh.edu.pl");

        meetingStartService.startMeeting(
                meeting.getId(), hostId
        );

        assertThrows(IllegalStateException.class, () ->
                meetingStartService.startMeeting(
                        meeting.getId(), hostId
                )
        );

        assertEquals(
                1,
                tokenDeliveryService.getSentTokens().size()
        );

        assertEquals(
                1,
                anonymousParticipantRepository
                        .findByMeetingId(meeting.getId()).size()
        );

        assertEquals(
                MeetingStatus.CHAT,
                meetingRepository.findById(meeting.getId())
                        .orElseThrow().getStatus()
        );
    }
    @Test
    void shouldNotStartMeetingWithoutAcceptedParticipants() {

        Registration pending = new Registration(
                meeting.getId(),
                "student1@student.agh.edu.pl"
        );

        registrationRepository.save(pending);

        assertThrows(IllegalStateException.class, () ->
                meetingStartService.startMeeting(
                        meeting.getId(), hostId
                )
        );

        assertTrue(tokenDeliveryService.getSentTokens().isEmpty());

        assertTrue(anonymousParticipantRepository
                .findByMeetingId(meeting.getId()).isEmpty());

        assertEquals(
                1,
                registrationRepository
                        .findByMeetingId(meeting.getId()).size()
        );

        assertEquals(
                MeetingStatus.REGISTRATION,
                meetingRepository.findById(meeting.getId())
                        .orElseThrow().getStatus()
        );
    }
    @Test
    void shouldStopSendingTokensWhenDeliveryFails() {

        addAcceptedRegistration("student1@student.agh.edu.pl");
        addAcceptedRegistration("student2@student.agh.edu.pl");
        addAcceptedRegistration("student3@student.agh.edu.pl");

        // Symulacja awarii przy drugiej próbie wysyłania
        tokenDeliveryService.failAtAttempt(2);

        // Próba rozpoczęcia spotkania
        assertThrows(TokenDeliveryException.class, () ->
                meetingStartService.startMeeting(
                        meeting.getId(), hostId
                )
        );

        // Tylko jedna wiadomość została wysłana
        assertEquals(
                1,
                tokenDeliveryService.getSentTokens().size()
        );

        // Wszystkie zgłoszenia nadal istnieją
        assertEquals(
                3,
                registrationRepository
                        .findByMeetingId(meeting.getId()).size()
        );

        // Spotkanie nadal znajduje się w fazie rejestracji
        assertEquals(
                MeetingStatus.REGISTRATION,
                meetingRepository.findById(meeting.getId())
                        .orElseThrow().getStatus()
        );
    }
    @Test
    void shouldMarkTransactionForRollbackWhenDeliveryFails() {

        addAcceptedRegistration("student1@student.agh.edu.pl");
        addAcceptedRegistration("student2@student.agh.edu.pl");
        addAcceptedRegistration("student3@student.agh.edu.pl");

        tokenDeliveryService.failAtAttempt(2);

        TransactionTemplate transactionTemplate =
                new TransactionTemplate(transactionManager);

        transactionTemplate.executeWithoutResult(status -> {

            assertThrows(TokenDeliveryException.class, () ->
                    meetingStartService.startMeeting(
                            meeting.getId(), hostId
                    )
            );

            assertTrue(status.isRollbackOnly());

            // Zapobiega próbie zatwierdzenia nieudanej transakcji
            status.setRollbackOnly();
        });

        assertEquals(
                1,
                tokenDeliveryService.getSentTokens().size()
        );
    }
    // Kompletny proces anonimizacji uczestników
    @Test
    void shouldAnonymizeParticipantsAfterMeetingStart() {

        UUID meetingId = meeting.getId();

        // Rejestracja trzech studentów
        Registration first = registrationService.register(
                meetingId, "student1@student.agh.edu.pl");

        Registration second = registrationService.register(
                meetingId, "student2@student.agh.edu.pl");

        Registration third = registrationService.register(
                meetingId, "student3@student.agh.edu.pl");

        // Akceptacja dwóch studentów
        registrationService.acceptRegistration(
                meetingId, first.getId(), hostId);

        registrationService.acceptRegistration(
                meetingId, second.getId(), hostId);

        // Odrzucenie trzeciego studenta
        registrationService.rejectRegistration(
                meetingId, third.getId(), hostId);

        // Sprawdzenie liczby zgłoszeń przed startem
        assertEquals(
                3,
                registrationService
                        .getRegistrations(meetingId, hostId).size()
        );

        // Rozpoczęcie spotkania
        meetingStartService.startMeeting(meetingId, hostId);

        // Usunięcie wszystkich danych rejestracyjnych
        assertTrue(
                registrationRepository
                        .findByMeetingId(meetingId).isEmpty()
        );

        // Sprawdzenie liczby anonimowych uczestników
        assertEquals(
                2,
                anonymousParticipantRepository
                        .findByMeetingId(meetingId).size()
        );

        // Sprawdzenie liczby wysłanych tokenów
        var sentTokens = tokenDeliveryService.getSentTokens();

        assertEquals(2, sentTokens.size());

        // Sprawdzenie, czy tokeny otrzymały właściwe osoby
        assertEquals(
                java.util.Set.of(first.getEmail(), second.getEmail()),
                java.util.Set.of(
                        sentTokens.getFirst().email(),
                        sentTokens.get(1).email()
                )
        );

        // Uwierzytelnienie obu uczestników
        int firstAnonymousId =
                participantService.authenticateParticipant(
                        meetingId, sentTokens.getFirst().token());

        int secondAnonymousId =
                participantService.authenticateParticipant(
                        meetingId, sentTokens.get(1).token());

        // Uczestnicy muszą posiadać różne anonimowe ID
        assertNotEquals(firstAnonymousId, secondAnonymousId);

        // Sprawdzenie zakresu anonimowych ID
        assertTrue(firstAnonymousId >= 1000
                && firstAnonymousId <= 9999);

        assertTrue(secondAnonymousId >= 1000
                && secondAnonymousId <= 9999);

        // Prowadzący nie może już pobrać listy zgłoszeń
        assertThrows(IllegalStateException.class, () -> {
            registrationService.getRegistrations(
                    meetingId, hostId);
        });
    }
    @Test
    void shouldNotAffectOtherMeetingWhenStartingChat() {

        String email = "student1@student.agh.edu.pl";

        // Zapisanie uczestnika na pierwsze spotkanie
        addAcceptedRegistration(email);

        // Utworzenie drugiego spotkania
        Meeting secondMeeting = new Meeting(
                "Drugie spotkanie", hostId
        );

        meetingRepository.save(secondMeeting);

        // Ten sam uczestnik zapisuje się na drugie spotkanie
        Registration secondRegistration = new Registration(
                secondMeeting.getId(), email
        );

        registrationRepository.save(secondRegistration);

        registrationRepository.updateStatus(
                secondRegistration.getId(),
                RegistrationStatus.ACCEPTED
        );

        // Rozpoczęcie tylko pierwszego spotkania
        meetingStartService.startMeeting(
                meeting.getId(), hostId
        );

        // Pierwsze spotkanie rozpoczęte
        assertEquals(
                MeetingStatus.CHAT,
                meetingRepository.findById(meeting.getId())
                        .orElseThrow().getStatus()
        );

        // Zgłoszenia pierwszego spotkania usunięte
        assertTrue(
                registrationRepository
                        .findByMeetingId(meeting.getId()).isEmpty()
        );

        // Drugie spotkanie nadal w fazie rejestracji
        assertEquals(
                MeetingStatus.REGISTRATION,
                meetingRepository.findById(secondMeeting.getId())
                        .orElseThrow().getStatus()
        );

        // Zgłoszenie drugiego spotkania zachowane
        var registrations = registrationRepository
                .findByMeetingId(secondMeeting.getId());

        assertEquals(1, registrations.size());

        assertEquals(
                secondRegistration.getId(),
                registrations.getFirst().getId()
        );

        assertEquals(
                RegistrationStatus.ACCEPTED,
                registrations.getFirst().getStatus()
        );

        // Brak anonimowych uczestników drugiego spotkania
        assertTrue(
                anonymousParticipantRepository
                        .findByMeetingId(secondMeeting.getId()).isEmpty()
        );

        // Wysłano tylko jeden token
        assertEquals(
                1, tokenDeliveryService.getSentTokens().size()
        );

        // Token dotyczy pierwszego spotkania
        assertEquals(
                meeting.getId(),
                tokenDeliveryService.getSentTokens()
                        .getFirst().meetingId()
        );
    }
}