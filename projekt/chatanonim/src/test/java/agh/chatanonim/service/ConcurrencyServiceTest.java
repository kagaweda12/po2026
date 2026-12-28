package agh.chatanonim.service;

import agh.chatanonim.model.Meeting;
import agh.chatanonim.repository.MeetingRepository;
import agh.chatanonim.repository.RegistrationRepository;
import agh.chatanonim.model.MeetingStatus;
import agh.chatanonim.model.Registration;
import agh.chatanonim.repository.AnonymousParticipantRepository;


import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.context.annotation.Import;

import java.util.UUID;
import java.util.concurrent.Callable;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Import(MeetingStartServiceTest.TestConfig.class)
class ConcurrencyServiceTest {

    @Autowired
    private MeetingService meetingService;

    @Autowired
    private RegistrationService registrationService;

    @Autowired
    private RegistrationRepository registrationRepository;

    @Autowired
    private MeetingRepository meetingRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private MeetingStartService meetingStartService;

    @Autowired
    private AnonymousParticipantRepository participantRepository;

    @Autowired
    private TestTokenDeliveryService tokenDeliveryService;

    private UUID hostId;
    private Meeting meeting;

    @BeforeEach
    void setUp() {

        tokenDeliveryService.reset();

        // Sprawdzenie połączenia z bazą testową
        String database = jdbcTemplate.queryForObject(
                "SELECT current_database()", String.class);

        assertEquals("chatanonim_test", database);

        hostId = UUID.randomUUID();

        meeting = meetingService.createMeeting(
                "TEST_ROLLBACK_CONCURRENCY_" + UUID.randomUUID(),
                hostId);
    }

    @AfterEach
    void cleanUp() {

        if (meeting != null &&
                meetingRepository.findById(meeting.getId()).isPresent()) {

            jdbcTemplate.queryForObject(
                    "SELECT test_support.cleanup_rollback_test(?)",
                    Object.class,
                    meeting.getId());
        }
        tokenDeliveryService.reset();
    }

    private void addAcceptedRegistration(String email) {

        Registration registration =
                registrationService.register(
                        meeting.getId(), email);

        registrationService.acceptRegistration(
                meeting.getId(),
                registration.getId(),
                hostId);
    }

    // Test 1 - jednoczesna rejestracja tego samego emaila
    @Test
    void shouldAllowOnlyOneConcurrentRegistration()
            throws Exception {

        String email = "student1@student.agh.edu.pl";

        // Utworzenie dwóch wątków
        ExecutorService executor = Executors.newFixedThreadPool(2);

        // Synchronizacja rozpoczęcia obu operacji
        CyclicBarrier barrier = new CyclicBarrier(2);

        try {

            Callable<Boolean> registrationTask = () -> {

                barrier.await(10, TimeUnit.SECONDS);

                try {

                    registrationService.register(
                            meeting.getId(), email);

                    return true;

                } catch (IllegalStateException e) {

                    assertEquals(
                            "Uczestnik jest juz zarejestrowany",
                            e.getMessage());

                    return false;
                }
            };

            // Uruchomienie dwóch prób rejestracji
            Future<Boolean> firstResult =
                    executor.submit(registrationTask);

            Future<Boolean> secondResult =
                    executor.submit(registrationTask);

            // Pobranie wyników obu wątków
            boolean firstSuccess =
                    firstResult.get(15, TimeUnit.SECONDS);

            boolean secondSuccess =
                    secondResult.get(15, TimeUnit.SECONDS);

            // Dokładnie jedna rejestracja powinna się udać
            assertNotEquals(firstSuccess, secondSuccess);

            // Sprawdzenie liczby zgłoszeń w bazie
            var registrations = registrationRepository
                    .findByMeetingId(meeting.getId());

            assertEquals(1, registrations.size());

            assertEquals(email, registrations.getFirst().getEmail());

        } finally {

            executor.shutdownNow();

            assertTrue(executor.awaitTermination(
                    15, TimeUnit.SECONDS));
        }
    }
    // Test 2 - jednoczesne rozpoczęcie spotkania
    @Test
    void shouldAllowOnlyOneConcurrentMeetingStart()
            throws Exception {

        // Przygotowanie zaakceptowanych uczestników
        addAcceptedRegistration("student1@student.agh.edu.pl");
        addAcceptedRegistration("student2@student.agh.edu.pl");
        addAcceptedRegistration("student3@student.agh.edu.pl");

        ExecutorService executor = Executors.newFixedThreadPool(2);

        CyclicBarrier barrier = new CyclicBarrier(2);

        try {

            Callable<Boolean> startTask = () -> {

                barrier.await(10, TimeUnit.SECONDS);

                try {

                    meetingStartService.startMeeting(
                            meeting.getId(), hostId);

                    return true;

                } catch (IllegalStateException e) {

                    assertEquals(
                            "Spotkanie nie jest w fazie rejestracji.",
                            e.getMessage());

                    return false;
                }
            };

            // Dwie równoczesne próby rozpoczęcia spotkania
            Future<Boolean> firstResult =
                    executor.submit(startTask);

            Future<Boolean> secondResult =
                    executor.submit(startTask);

            boolean firstSuccess =
                    firstResult.get(15, TimeUnit.SECONDS);

            boolean secondSuccess =
                    secondResult.get(15, TimeUnit.SECONDS);

            // Tylko jedna próba powinna się udać
            assertNotEquals(firstSuccess, secondSuccess);

            // Sprawdzenie statusu spotkania
            assertEquals(
                    MeetingStatus.CHAT,
                    meetingRepository.findById(meeting.getId())
                            .orElseThrow().getStatus()
            );

            // Sprawdzenie liczby anonimowych uczestników
            assertEquals(
                    3,
                    participantRepository
                            .findByMeetingId(meeting.getId()).size()
            );

            // Sprawdzenie liczby wysłanych tokenów
            assertEquals(
                    3,
                    tokenDeliveryService.getSentTokens().size()
            );

            // Sprawdzenie usunięcia zgłoszeń
            assertTrue(
                    registrationRepository
                            .findByMeetingId(meeting.getId()).isEmpty()
            );

        } finally {

            executor.shutdownNow();

            assertTrue(executor.awaitTermination(
                    15, TimeUnit.SECONDS));
        }
    }
    // Test 3 - rejestracja podczas rozpoczynania spotkania
    @Test
    void shouldHandleConcurrentRegistrationAndMeetingStart()
            throws Exception {

        // Dwóch wcześniej zaakceptowanych uczestników
        addAcceptedRegistration("student1@student.agh.edu.pl");
        addAcceptedRegistration("student2@student.agh.edu.pl");

        String lateEmail = "student3@student.agh.edu.pl";

        ExecutorService executor = Executors.newFixedThreadPool(2);

        CyclicBarrier barrier = new CyclicBarrier(2);

        try {

            // Pierwszy wątek - rozpoczęcie spotkania
            Callable<Boolean> startTask = () -> {

                barrier.await(10, TimeUnit.SECONDS);

                meetingStartService.startMeeting(
                        meeting.getId(), hostId);

                return true;
            };

            // Drugi wątek - próba rejestracji studenta
            Callable<Boolean> registrationTask = () -> {

                barrier.await(10, TimeUnit.SECONDS);

                try {

                    registrationService.register(
                            meeting.getId(), lateEmail);

                    return true;

                } catch (IllegalStateException e) {

                    assertEquals(
                            "Rejestracja jest zamknieta",
                            e.getMessage());

                    return false;
                }
            };

            // Uruchomienie obu operacji
            Future<Boolean> startResult =
                    executor.submit(startTask);

            Future<Boolean> registrationResult =
                    executor.submit(registrationTask);

            // Oczekiwanie na zakończenie obu wątków
            boolean meetingStarted =
                    startResult.get(15, TimeUnit.SECONDS);

            boolean registrationAccepted =
                    registrationResult.get(15, TimeUnit.SECONDS);

            // Spotkanie musi zostać rozpoczęte
            assertTrue(meetingStarted);

            // Informacja, który scenariusz wystąpił
            if (registrationAccepted) {

                System.out.println(
                        "Student zarejestrowal sie przed startem spotkania");

            } else {

                System.out.println(
                        "Rejestracja zostala odrzucona po starcie spotkania");
            }

            // Sprawdzenie statusu spotkania
            assertEquals(
                    MeetingStatus.CHAT,
                    meetingRepository.findById(meeting.getId())
                            .orElseThrow().getStatus()
            );

            // Brak danych rejestracyjnych po rozpoczęciu czatu
            assertTrue(
                    registrationRepository
                            .findByMeetingId(meeting.getId()).isEmpty()
            );

            // Tylko dwóch anonimowych uczestników
            assertEquals(
                    2,
                    participantRepository
                            .findByMeetingId(meeting.getId()).size()
            );

            // Tylko dwa wysłane tokeny
            assertEquals(
                    2,
                    tokenDeliveryService.getSentTokens().size()
            );

            // Spóźniony student nie może otrzymać tokenu
            for (var sentToken : tokenDeliveryService.getSentTokens()) {

                assertNotEquals(lateEmail, sentToken.email());
            }

        } finally {

            executor.shutdownNow();

            assertTrue(executor.awaitTermination(
                    15, TimeUnit.SECONDS));
        }
    }
}