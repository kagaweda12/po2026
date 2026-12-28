package agh.chatanonim.service;

import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;
import agh.chatanonim.model.Survey;
import agh.chatanonim.model.SurveyStatus;

import agh.chatanonim.repository.MeetingRepository;
import agh.chatanonim.repository.SurveyRepository;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.concurrent.CountDownLatch;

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
class SurveyConcurrencyTest {

    @Autowired
    private SurveyService surveyService;

    @Autowired
    private MeetingService meetingService;

    @Autowired
    private MeetingRepository meetingRepository;

    @Autowired
    private SurveyRepository surveyRepository;

    @Autowired
    private TokenService tokenService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private Meeting meeting;
    private UUID hostId;
    private String token;

    private static final int ANONYMOUS_ID = 1001;

    @BeforeEach
    void setUp() {

        // Sprawdzenie bazy testowej
        String database = jdbcTemplate.queryForObject(
                "SELECT current_database()",
                String.class
        );

        assertEquals("chatanonim_test", database);

        hostId = UUID.randomUUID();

        // Utworzenie spotkania w fazie czatu
        meeting = new Meeting(
                UUID.randomUUID(),
                "TEST_ROLLBACK_SURVEY_" + UUID.randomUUID(),
                hostId,
                MeetingStatus.CHAT
        );

        meetingRepository.save(meeting);

        // Dodanie anonimowego uczestnika
        token = addParticipant(ANONYMOUS_ID);

        // Zakonczenie czatu i utworzenie ankiety
        meetingService.endChat(meeting.getId(), hostId);

        assertEquals(
                SurveyStatus.PENDING,
                getStoredSurvey().getStatus()
        );
    }

    @AfterEach
    void cleanUp() {

        // Usuniecie danych po tescie
        if (meeting != null &&
                meetingRepository.findById(meeting.getId()).isPresent()) {

            jdbcTemplate.queryForObject(
                    "SELECT test_support.cleanup_rollback_test(?)",
                    Object.class,
                    meeting.getId()
            );
        }
    }

    // Dodanie uczestnika do bazy
    private String addParticipant(int anonymousId) {

        String participantToken = tokenService.generateToken();

        jdbcTemplate.update("""
                INSERT INTO session.anonymous_participant
                    (meeting_id, anonymous_id, token_hash, blocked)
                VALUES (?, ?, ?, FALSE)
                """,
                meeting.getId(),
                anonymousId,
                tokenService.hashToken(participantToken)
        );

        return participantToken;
    }

    // Pobranie aktualnego stanu ankiety z bazy
    private Survey getStoredSurvey() {

        return surveyRepository
                .findByMeetingIdAndAnonymousId(
                        meeting.getId(),
                        ANONYMOUS_ID
                )
                .orElseThrow();
    }

    // Wynik pojedynczej operacji
    private record OperationResult(
            Survey survey,
            IllegalStateException exception
    ) {
    }

    // Uruchomienie operacji po osiagnieciu bariery
    private OperationResult executeOperation(
            CyclicBarrier barrier,
            Callable<Survey> operation
    ) throws Exception {

        barrier.await(10, TimeUnit.SECONDS);

        try {

            return new OperationResult(
                    operation.call(),
                    null
            );

        } catch (IllegalStateException exception) {

            return new OperationResult(
                    null,
                    exception
            );
        }
    }

    // Rownoczesne wykonanie dwoch operacji
    private Survey runCompetingOperations(
            Callable<Survey> firstOperation,
            Callable<Survey> secondOperation
    ) throws Exception {

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        CyclicBarrier barrier = new CyclicBarrier(2);

        try {

            Future<OperationResult> first = executor.submit(
                    () -> executeOperation(barrier, firstOperation)
            );

            Future<OperationResult> second = executor.submit(
                    () -> executeOperation(barrier, secondOperation)
            );

            OperationResult result1 =
                    first.get(20, TimeUnit.SECONDS);

            OperationResult result2 =
                    second.get(20, TimeUnit.SECONDS);

            // Dokladnie jedna operacja musi sie udac
            assertNotEquals(
                    result1.survey() != null,
                    result2.survey() != null
            );

            OperationResult winner =
                    result1.survey() != null ? result1 : result2;

            OperationResult loser =
                    result1.survey() == null ? result1 : result2;

            assertNotNull(winner.survey());
            assertNull(winner.exception());

            assertNull(loser.survey());
            assertNotNull(loser.exception());

            return winner.survey();

        } finally {

            executor.shutdownNow();

            assertTrue(
                    executor.awaitTermination(15, TimeUnit.SECONDS),
                    "Watki testowe nie zakonczyly pracy"
            );
        }
    }

    // 1. Dwie jednoczesne proby glosowania
    @Test
    void shouldAllowOnlyOneConcurrentSubmission()
            throws Exception {

        Survey winner = runCompetingOperations(

                () -> surveyService.submitSurvey(
                        meeting.getId(),
                        token,
                        80,
                        "Pierwszy glos"
                ),

                () -> surveyService.submitSurvey(
                        meeting.getId(),
                        token,
                        40,
                        "Drugi glos"
                )
        );

        Survey stored = getStoredSurvey();

        assertEquals(
                SurveyStatus.SUBMITTED,
                stored.getStatus()
        );

        assertEquals(winner.getScore(), stored.getScore());
        assertEquals(winner.getComment(), stored.getComment());

        assertTrue(
                (stored.getScore() == 80 &&
                        "Pierwszy glos".equals(stored.getComment()))
                        ||
                        (stored.getScore() == 40 &&
                                "Drugi glos".equals(stored.getComment()))
        );

        assertEquals(
                1,
                surveyRepository
                        .findByMeetingId(meeting.getId())
                        .size()
        );
    }

    // 2. Jednoczesne glosowanie i pominiecie ankiety
    @Test
    void shouldAllowOnlyOneConcurrentSubmitOrSkip()
            throws Exception {

        Survey winner = runCompetingOperations(

                () -> surveyService.submitSurvey(
                        meeting.getId(),
                        token,
                        90,
                        "Dobre spotkanie"
                ),

                () -> surveyService.skipSurvey(
                        meeting.getId(),
                        token
                )
        );

        Survey stored = getStoredSurvey();

        assertEquals(winner.getStatus(), stored.getStatus());

        assertTrue(
                stored.getStatus() == SurveyStatus.SUBMITTED
                        ||
                        stored.getStatus() == SurveyStatus.SKIPPED
        );

        if (stored.getStatus() == SurveyStatus.SUBMITTED) {

            assertEquals(90, stored.getScore());
            assertEquals("Dobre spotkanie", stored.getComment());

        } else {

            assertNull(stored.getScore());
            assertNull(stored.getComment());
        }
    }

    // 3. Dwie jednoczesne proby pominiecia ankiety
    @Test
    void shouldAllowOnlyOneConcurrentSkip()
            throws Exception {

        Survey winner = runCompetingOperations(

                () -> surveyService.skipSurvey(
                        meeting.getId(),
                        token
                ),

                () -> surveyService.skipSurvey(
                        meeting.getId(),
                        token
                )
        );

        Survey stored = getStoredSurvey();

        assertEquals(SurveyStatus.SKIPPED, winner.getStatus());
        assertEquals(SurveyStatus.SKIPPED, stored.getStatus());

        assertNull(stored.getScore());
        assertNull(stored.getComment());

        assertEquals(
                1,
                surveyRepository
                        .findByMeetingId(meeting.getId())
                        .size()
        );
    }
    // Sprawdzenie blokady transakcji w PostgreSQL
    private void waitForDatabaseLock(
            int blockingPid,
            int waitingPid
    ) throws InterruptedException {

        long deadline = System.nanoTime()
                + TimeUnit.SECONDS.toNanos(10);

        while (System.nanoTime() < deadline) {

            Boolean blocked = jdbcTemplate.queryForObject(
                    "SELECT ? = ANY(pg_blocking_pids(?))",
                    Boolean.class,
                    blockingPid,
                    waitingPid
            );

            if (Boolean.TRUE.equals(blocked)) {
                return;
            }

            Thread.sleep(100);
        }

        fail("Nie wykryto oczekiwanej blokady transakcji");
    }
    // Wykonanie dwoch operacji w ustalonej kolejnosci
    private void runWithDatabaseLock(
            Runnable firstOperation,
            Runnable secondOperation
    ) throws Exception {

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        TransactionTemplate transaction =
                new TransactionTemplate(transactionManager);

        transaction.setTimeout(30);

        CountDownLatch firstReady = new CountDownLatch(1);
        CountDownLatch secondReady = new CountDownLatch(1);
        CountDownLatch release = new CountDownLatch(1);

        int[] processIds = new int[2];

        try {

            Future<?> first = executor.submit(() -> {

                transaction.executeWithoutResult(status -> {

                    processIds[0] = jdbcTemplate.queryForObject(
                            "SELECT pg_backend_pid()",
                            Integer.class
                    );

                    firstOperation.run();

                    firstReady.countDown();

                    try {

                        if (!release.await(20, TimeUnit.SECONDS)) {
                            throw new IllegalStateException(
                                    "Przekroczono czas oczekiwania"
                            );
                        }

                    } catch (InterruptedException exception) {

                        Thread.currentThread().interrupt();

                        throw new IllegalStateException(exception);
                    }
                });
            });

            assertTrue(firstReady.await(10, TimeUnit.SECONDS));

            Future<?> second = executor.submit(() -> {

                transaction.executeWithoutResult(status -> {

                    processIds[1] = jdbcTemplate.queryForObject(
                            "SELECT pg_backend_pid()",
                            Integer.class
                    );

                    secondReady.countDown();

                    secondOperation.run();
                });
            });

            assertTrue(secondReady.await(10, TimeUnit.SECONDS));

            // Potwierdzenie blokady w bazie
            waitForDatabaseLock(processIds[0], processIds[1]);

            // Zatwierdzenie pierwszej transakcji
            release.countDown();

            first.get(15, TimeUnit.SECONDS);
            second.get(15, TimeUnit.SECONDS);

        } finally {

            release.countDown();

            executor.shutdownNow();

            assertTrue(executor.awaitTermination(
                    35, TimeUnit.SECONDS
            ));
        }
    }
    // 4. Glosowanie przed zamknieciem spotkania
    @Test
    void shouldSaveVoteBeforeMeetingIsFinished()
            throws Exception {

        runWithDatabaseLock(

                () -> surveyService.submitSurvey(
                        meeting.getId(),
                        token,
                        85,
                        "Dobre zajecia"
                ),

                () -> surveyService.finishMeeting(
                        meeting.getId(),
                        hostId
                )
        );

        Survey stored = getStoredSurvey();

        assertEquals(SurveyStatus.SUBMITTED, stored.getStatus());
        assertEquals(85, stored.getScore());
        assertEquals("Dobre zajecia", stored.getComment());

        Meeting finished = meetingRepository
                .findById(meeting.getId())
                .orElseThrow();

        assertEquals(MeetingStatus.FINISHED, finished.getStatus());
    }
    // 5. Zamkniecie spotkania przed glosowaniem
    @Test
    void shouldRejectVoteWhenMeetingIsFinishedFirst()
            throws Exception {

        var exception = assertThrows(
                java.util.concurrent.ExecutionException.class,
                () -> runWithDatabaseLock(

                        () -> surveyService.finishMeeting(
                                meeting.getId(),
                                hostId
                        ),

                        () -> surveyService.submitSurvey(
                                meeting.getId(),
                                token,
                                85,
                                "Spozniony glos"
                        )
                )
        );

        assertInstanceOf(
                SecurityException.class,
                exception.getCause()
        );

        Survey stored = getStoredSurvey();

        assertEquals(SurveyStatus.PENDING, stored.getStatus());
        assertNull(stored.getScore());
        assertNull(stored.getComment());

        Meeting finished = meetingRepository
                .findById(meeting.getId())
                .orElseThrow();

        assertEquals(MeetingStatus.FINISHED, finished.getStatus());
    }
}