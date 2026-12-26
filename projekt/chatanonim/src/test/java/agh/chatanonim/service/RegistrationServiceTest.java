package agh.chatanonim.service;

import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;
import agh.chatanonim.model.Registration;
import agh.chatanonim.model.RegistrationStatus;
import agh.chatanonim.repository.MeetingRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;


import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class RegistrationServiceTest {

    @Autowired
    private RegistrationService registrationService;

    @Autowired
    private MeetingService meetingService;

    @Autowired
    private MeetingRepository meetingRepository;

    private UUID hostId;
    private Meeting meeting;

    // Przygotowanie spotkania przed kazdym testem
    @BeforeEach
    void setUp() {

        hostId = UUID.randomUUID();

        meeting = meetingService.createMeeting(
                "Testowe spotkanie", hostId);
    }

    // Test 1 - rejestracja studenta AGH
    @Test
    void shouldRegisterStudent() {

        Registration registration =
                registrationService.register(
                        meeting.getId(),
                        "student1@student.agh.edu.pl");

        assertNotNull(registration.getId());

        assertEquals(meeting.getId(),
                registration.getMeetingId());

        assertEquals("student1@student.agh.edu.pl",
                registration.getEmail());

        assertEquals(RegistrationStatus.PENDING,
                registration.getStatus());
    }

    // Test 2 - rejestracja pracownika AGH
    @Test
    void shouldRegisterEmployee() {

        Registration registration =
                registrationService.register(
                        meeting.getId(),
                        "pracownik@agh.edu.pl");

        assertEquals("pracownik@agh.edu.pl",
                registration.getEmail());

        assertEquals(RegistrationStatus.PENDING,
                registration.getStatus());
    }

    // Test 3 - usuwanie spacji i zmiana wielkosci liter
    @Test
    void shouldNormalizeEmail() {

        Registration registration =
                registrationService.register(
                        meeting.getId(),
                        "  STUDENT1@STUDENT.AGH.EDU.PL  ");

        assertEquals("student1@student.agh.edu.pl",
                registration.getEmail());
    }

    // Test 4 - niedozwolona domena
    @Test
    void shouldRejectInvalidEmailDomain() {

        assertThrows(IllegalArgumentException.class, () -> {
            registrationService.register(
                    meeting.getId(), "student@gmail.com");
        });
    }

    // Test 5 - pusty adres email
    @Test
    void shouldRejectEmptyEmail() {

        assertThrows(IllegalArgumentException.class, () -> {
            registrationService.register(
                    meeting.getId(), "   ");
        });

        assertThrows(IllegalArgumentException.class, () -> {
            registrationService.register(
                    meeting.getId(), null);
        });
    }

    // Test 6 - ponowna rejestracja tego samego uczestnika
    @Test
    void shouldRejectDuplicateRegistration() {

        registrationService.register(
                meeting.getId(),
                "student1@student.agh.edu.pl");

        assertThrows(IllegalStateException.class, () -> {
            registrationService.register(
                    meeting.getId(),
                    "STUDENT1@student.agh.edu.pl");
        });
    }

    // Test 7 - pobieranie listy zgloszen
    @Test
    void shouldGetRegistrations() {

        registrationService.register(
                meeting.getId(),
                "student1@student.agh.edu.pl");

        registrationService.register(
                meeting.getId(),
                "student2@student.agh.edu.pl");

        List<Registration> registrations =
                registrationService.getRegistrations(
                        meeting.getId(), hostId);

        assertEquals(2, registrations.size());

        for (Registration registration : registrations) {

            assertEquals(meeting.getId(),
                    registration.getMeetingId());
        }
    }

    // Test 8 - akceptacja uczestnika
    @Test
    void shouldAcceptRegistration() {

        Registration registration =
                registrationService.register(
                        meeting.getId(),
                        "student1@student.agh.edu.pl");

        registrationService.acceptRegistration(
                meeting.getId(),
                registration.getId(),
                hostId);

        List<Registration> registrations =
                registrationService.getRegistrations(
                        meeting.getId(), hostId);

        assertEquals(RegistrationStatus.ACCEPTED,
                registrations.getFirst().getStatus());
    }

    // Test 9 - odrzucenie uczestnika
    @Test
    void shouldRejectRegistration() {

        Registration registration =
                registrationService.register(
                        meeting.getId(),
                        "student1@student.agh.edu.pl");

        registrationService.rejectRegistration(
                meeting.getId(),
                registration.getId(),
                hostId);

        List<Registration> registrations =
                registrationService.getRegistrations(
                        meeting.getId(), hostId);

        assertEquals(RegistrationStatus.REJECTED,
                registrations.getFirst().getStatus());
    }

    // Test 10 - ponowne rozpatrzenie zgloszenia
    @Test
    void shouldPreventSecondDecision() {

        Registration registration =
                registrationService.register(
                        meeting.getId(),
                        "student1@student.agh.edu.pl");

        registrationService.acceptRegistration(
                meeting.getId(),
                registration.getId(),
                hostId);

        assertThrows(IllegalStateException.class, () -> {
            registrationService.rejectRegistration(
                    meeting.getId(),
                    registration.getId(),
                    hostId);
        });
    }

    // Test 11 - dostep obcego prowadzacego do danych
    @Test
    void shouldPreventUnauthorizedAccess() {

        UUID wrongHostId = UUID.randomUUID();

        Registration registration =
                registrationService.register(
                        meeting.getId(),
                        "student1@student.agh.edu.pl");

        assertThrows(SecurityException.class, () -> {
            registrationService.getRegistrations(
                    meeting.getId(), wrongHostId);
        });

        assertThrows(SecurityException.class, () -> {
            registrationService.acceptRegistration(
                    meeting.getId(),
                    registration.getId(),
                    wrongHostId);
        });

        assertThrows(SecurityException.class, () -> {
            registrationService.rejectRegistration(
                    meeting.getId(),
                    registration.getId(),
                    wrongHostId);
        });
    }

    // Test 12 - akceptacja zgloszenia z innego spotkania
    @Test
    void shouldRejectRegistrationFromAnotherMeeting() {

        Meeting otherMeeting =
                meetingService.createMeeting(
                        "Drugie spotkanie",
                        UUID.randomUUID());

        Registration registration =
                registrationService.register(
                        otherMeeting.getId(),
                        "student1@student.agh.edu.pl");

        assertThrows(IllegalArgumentException.class, () -> {
            registrationService.acceptRegistration(
                    meeting.getId(),
                    registration.getId(),
                    hostId);
        });
    }

    // Test 13 - rejestracja po rozpoczeciu czatu
    @Test
    void shouldPreventRegistrationAfterChatStarted() {

        meetingRepository.updateStatus(
                meeting.getId(),
                MeetingStatus.CHAT);

        assertThrows(IllegalStateException.class, () -> {
            registrationService.register(
                    meeting.getId(),
                    "student1@student.agh.edu.pl");
        });
    }

    // Test 14 - blokada dostepu do danych po starcie czatu
    @Test
    void shouldBlockAccessAfterChatStarted() {

        Registration registration =
                registrationService.register(
                        meeting.getId(),
                        "student1@student.agh.edu.pl");

        // Przygotowanie spotkania w fazie czatu
        meetingRepository.updateStatus(
                meeting.getId(),
                MeetingStatus.CHAT);

        // Brak możliwości odczytu adresów email
        assertThrows(IllegalStateException.class, () -> {
            registrationService.getRegistrations(
                    meeting.getId(), hostId);
        });

        // Brak możliwości akceptacji uczestnika
        assertThrows(IllegalStateException.class, () -> {
            registrationService.acceptRegistration(
                    meeting.getId(),
                    registration.getId(),
                    hostId);
        });

        // Brak możliwości odrzucenia uczestnika
        assertThrows(IllegalStateException.class, () -> {
            registrationService.rejectRegistration(
                    meeting.getId(),
                    registration.getId(),
                    hostId);
        });
    }
}