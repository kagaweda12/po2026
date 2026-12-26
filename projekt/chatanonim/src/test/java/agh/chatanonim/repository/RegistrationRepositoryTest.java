package agh.chatanonim.repository;

import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.Registration;
import agh.chatanonim.model.RegistrationStatus;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@Transactional
class RegistrationRepositoryTest {

    @Autowired
    private RegistrationRepository registrationRepository;

    @Autowired
    private MeetingRepository meetingRepository;

    private Meeting meeting;

    // Tworzenie spotkania przed kazdym testem
    @BeforeEach
    void setUp() {

        meeting = new Meeting("Testowe spotkanie",
                UUID.randomUUID());

        meetingRepository.save(meeting);
    }

    // Test 1 - zapis i odczyt rejestracji
    @Test
    void shouldSaveAndFindRegistration() {

        Registration registration = new Registration(
                meeting.getId(), "student1@student.agh.edu.pl");

        registrationRepository.save(registration);

        Optional<Registration> result =
                registrationRepository.findById(registration.getId());

        assertTrue(result.isPresent());

        assertEquals(registration.getId(), result.get().getId());
        assertEquals(meeting.getId(), result.get().getMeetingId());

        assertEquals("student1@student.agh.edu.pl",
                result.get().getEmail());

        assertEquals(RegistrationStatus.PENDING,
                result.get().getStatus());
    }

    // Test 2 - pobieranie rejestracji danego spotkania
    @Test
    void shouldFindRegistrationsByMeetingId() {

        Registration r1 = new Registration(
                meeting.getId(), "student1@student.agh.edu.pl");

        Registration r2 = new Registration(
                meeting.getId(), "student2@student.agh.edu.pl");

        registrationRepository.save(r1);
        registrationRepository.save(r2);

        List<Registration> registrations =
                registrationRepository.findByMeetingId(meeting.getId());

        assertEquals(2, registrations.size());

        for (Registration registration : registrations) {
            assertEquals(meeting.getId(), registration.getMeetingId());
        }
    }

    // Test 3 - sprawdzenie istnienia adresu email
    @Test
    void shouldCheckIfEmailExists() {

        Registration registration = new Registration(
                meeting.getId(), "student1@student.agh.edu.pl");

        registrationRepository.save(registration);

        assertTrue(registrationRepository.existsByMeetingIdAndEmail(
                meeting.getId(), "student1@student.agh.edu.pl"));

        assertTrue(registrationRepository.existsByMeetingIdAndEmail(
                meeting.getId(), "STUDENT1@student.agh.edu.pl"));

        assertFalse(registrationRepository.existsByMeetingIdAndEmail(
                meeting.getId(), "student2@student.agh.edu.pl"));
    }

    // Test 4 - zmiana statusu rejestracji
    @Test
    void shouldUpdateRegistrationStatus() {

        Registration registration = new Registration(
                meeting.getId(), "student1@student.agh.edu.pl");

        registrationRepository.save(registration);

        registrationRepository.updateStatus(
                registration.getId(), RegistrationStatus.ACCEPTED);

        Optional<Registration> result =
                registrationRepository.findById(registration.getId());

        assertTrue(result.isPresent());

        assertEquals(RegistrationStatus.ACCEPTED,
                result.get().getStatus());
    }

    // Test 5 - wyszukiwanie zaakceptowanych uczestnikow
    @Test
    void shouldFindRegistrationsByStatus() {

        Registration r1 = new Registration(
                meeting.getId(), "student1@student.agh.edu.pl");

        Registration r2 = new Registration(
                meeting.getId(), "student2@student.agh.edu.pl");

        registrationRepository.save(r1);
        registrationRepository.save(r2);

        registrationRepository.updateStatus(
                r1.getId(), RegistrationStatus.ACCEPTED);

        registrationRepository.updateStatus(
                r2.getId(), RegistrationStatus.REJECTED);

        List<Registration> accepted =
                registrationRepository.findByMeetingIdAndStatus(
                        meeting.getId(), RegistrationStatus.ACCEPTED);

        assertEquals(1, accepted.size());

        assertEquals(r1.getId(), accepted.getFirst().getId());

        assertEquals(RegistrationStatus.ACCEPTED,
                accepted.getFirst().getStatus());
    }
    @Test
    void shouldDeleteRegistrationsOnlyForSelectedMeeting() {

        Meeting firstMeeting = new Meeting(
                "Spotkanie 1", UUID.randomUUID()
        );

        Meeting secondMeeting = new Meeting(
                "Spotkanie 2", UUID.randomUUID()
        );

        meetingRepository.save(firstMeeting);
        meetingRepository.save(secondMeeting);

        UUID firstMeetingId = firstMeeting.getId();
        UUID secondMeetingId = secondMeeting.getId();

        Registration first = new Registration(
                firstMeetingId, "student1@student.agh.edu.pl"
        );

        Registration second = new Registration(
                firstMeetingId, "student2@student.agh.edu.pl"
        );

        Registration third = new Registration(
                secondMeetingId, "student3@student.agh.edu.pl"
        );

        registrationRepository.save(first);
        registrationRepository.save(second);
        registrationRepository.save(third);

        int deleted = registrationRepository.deleteByMeetingId(firstMeetingId);

        assertEquals(2, deleted);

        assertTrue(registrationRepository
                .findByMeetingId(firstMeetingId).isEmpty());

        assertEquals(1, registrationRepository
                .findByMeetingId(secondMeetingId).size());

        assertTrue(registrationRepository
                .findById(third.getId()).isPresent());
    }
    @Test
    void shouldReturnZeroWhenMeetingHasNoRegistrations() {

        UUID meetingId = UUID.randomUUID();

        int deleted = registrationRepository.deleteByMeetingId(meetingId);

        assertEquals(0, deleted);
    }
}