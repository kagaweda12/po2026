package agh.chatanonim.service;

import agh.chatanonim.model.Message;
import agh.chatanonim.model.BlockReason;

import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;

import agh.chatanonim.model.AnonymousParticipant;
import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;
import agh.chatanonim.repository.AnonymousParticipantRepository;
import agh.chatanonim.repository.MeetingRepository;
import agh.chatanonim.repository.MessageRepository;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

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
class ChatTransactionTest {

    @Autowired
    private ChatService chatService;

    @Autowired
    private MeetingRepository meetingRepository;

    @Autowired
    private MessageRepository messageRepository;

    @Autowired
    private AnonymousParticipantService participantService;

    @Autowired
    private AnonymousParticipantRepository participantRepository;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Autowired
    private MeetingService meetingService;

    @Autowired
    private PlatformTransactionManager transactionManager;

    private Meeting meeting;
    private String token;
    private String secondToken;
    private int anonymousId;

    @BeforeEach
    void setUp() {

        // Sprawdzenie polaczenia z baza testowa
        String database = jdbcTemplate.queryForObject(
                "SELECT current_database()", String.class
        );

        assertEquals("chatanonim_test", database);

        // Utworzenie spotkania testowego
        meeting = new Meeting(
                "TEST_ROLLBACK_" + UUID.randomUUID(),
                UUID.randomUUID()
        );

        meetingRepository.save(meeting);

        // Utworzenie anonimowego uczestnika
        token = participantService.createParticipant(
                meeting.getId()
        );

        // Utworzenie drugiego anonimowego uczestnika
        secondToken = participantService.createParticipant(
                meeting.getId()
        );

        // Rozpoczecie czatu
        meetingRepository.updateStatus(
                meeting.getId(), MeetingStatus.CHAT
        );

        anonymousId = participantService
                .authenticateParticipant(
                        meeting.getId(), token
                );
    }

    // Usuwanie danych po kazdym tescie
    @AfterEach
    void cleanUp() {

        if (meeting != null &&
                meetingRepository.findById(
                        meeting.getId()
                ).isPresent()) {

            jdbcTemplate.queryForObject(
                    "SELECT test_support.cleanup_rollback_test(?)",
                    Object.class,
                    meeting.getId()
            );
        }
    }
    // Test 1 - trwalosc blokady po wykryciu spamu
    @Test
    void shouldPersistBlockAfterSpamException() {

        // Wyslanie trzech poprawnych wiadomosci
        for (int i = 1; i <= 3; i++) {

            chatService.sendQuestion(
                    meeting.getId(),
                    token,
                    "Pytanie numer " + i
            );
        }

        // Czwarta wiadomosc powoduje wykrycie spamu
        assertThrows(SpamDetectedException.class, () ->
                chatService.sendQuestion(
                        meeting.getId(),
                        token,
                        "Czwarta wiadomosc"
                )
        );

        // Ponowne pobranie uczestnika z bazy danych
        AnonymousParticipant participant =
                participantRepository
                        .findByMeetingIdAndAnonymousId(
                                meeting.getId(), anonymousId
                        )
                        .orElseThrow();

        // Blokada musi pozostac zapisana
        assertTrue(participant.isBlocked());

        // Sprawdzenie trwalosci przyczyny blokady
        assertEquals(
                BlockReason.SPAM,
                participant.getBlockReason()
        );

        // W bazie powinny pozostac trzy wiadomosci
        assertEquals(3, messageRepository
                .findByMeetingIdOrderByCreatedAtAsc(
                        meeting.getId()
                ).size());

        // Ponowne uwierzytelnienie powinno byc niemozliwe
        assertThrows(SecurityException.class, () ->
                participantService.authenticateParticipant(
                        meeting.getId(), token
                )
        );

        // Kolejna proba wyslania wiadomosci
        assertThrows(SecurityException.class, () ->
                chatService.sendQuestion(
                        meeting.getId(),
                        token,
                        "Ponowna proba"
                )
        );
    }
    // Test 2 - jednoczesne wysylanie wiadomosci
    @Test
    void shouldPreventConcurrentSpam() throws Exception {

        // Dwie poprawne wiadomosci
        chatService.sendQuestion(
                meeting.getId(), token, "Pytanie 1"
        );

        chatService.sendQuestion(
                meeting.getId(), token, "Pytanie 2"
        );

        // Przygotowanie dwoch watkow
        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        CyclicBarrier barrier = new CyclicBarrier(2);

        try {

            // Zadanie wykonywane przez oba watki
            Callable<Boolean> task = () -> {

                // Oczekiwanie na drugi watek
                barrier.await(10, TimeUnit.SECONDS);

                try {

                    chatService.sendQuestion(
                            meeting.getId(),
                            token,
                            "Jednoczesna wiadomosc"
                    );

                    return true;

                } catch (SpamDetectedException e) {

                    return false;
                }
            };

            // Uruchomienie obu watkow
            Future<Boolean> first = executor.submit(task);
            Future<Boolean> second = executor.submit(task);

            // Pobranie wynikow
            boolean firstResult =
                    first.get(15, TimeUnit.SECONDS);

            boolean secondResult =
                    second.get(15, TimeUnit.SECONDS);

            // Tylko jedna wiadomosc powinna zostac zapisana
            assertNotEquals(firstResult, secondResult);

            // Sprawdzenie liczby wiadomosci
            assertEquals(3, messageRepository
                    .findByMeetingIdOrderByCreatedAtAsc(
                            meeting.getId()
                    ).size());

            // Sprawdzenie blokady uczestnika
            AnonymousParticipant participant =
                    participantRepository
                            .findByMeetingIdAndAnonymousId(
                                    meeting.getId(), anonymousId
                            )
                            .orElseThrow();

            assertTrue(participant.isBlocked());

        } finally {

            // Zakonczenie pracy watkow
            executor.shutdownNow();

            assertTrue(executor.awaitTermination(
                    15, TimeUnit.SECONDS
            ));
        }
    }
    @Test
    void shouldAllowOnlyOneConcurrentChatEnding()
            throws Exception {

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        CyclicBarrier barrier = new CyclicBarrier(2);

        try {

            Callable<Boolean> task = () -> {

                // Synchronizacja obu watkow
                barrier.await(10, TimeUnit.SECONDS);

                try {

                    meetingService.endChat(
                            meeting.getId(),
                            meeting.getHostId()
                    );

                    return true;

                } catch (IllegalStateException e) {

                    return false;
                }
            };

            // Jednoczesne zakonczenie czatu
            Future<Boolean> first = executor.submit(task);
            Future<Boolean> second = executor.submit(task);

            boolean firstResult =
                    first.get(15, TimeUnit.SECONDS);

            boolean secondResult =
                    second.get(15, TimeUnit.SECONDS);

            // Tylko jedna operacja powinna sie udac
            assertNotEquals(firstResult, secondResult);

            // Sprawdzenie koncowego statusu
            Meeting updatedMeeting = meetingRepository
                    .findById(meeting.getId())
                    .orElseThrow();

            assertEquals(
                    MeetingStatus.SURVEY,
                    updatedMeeting.getStatus()
            );

        } finally {

            executor.shutdownNow();

            assertTrue(executor.awaitTermination(
                    15, TimeUnit.SECONDS
            ));
        }
    }
    @Test
    void shouldHandleConcurrentMessageAndChatEnding()
            throws Exception {

        ExecutorService executor =
                Executors.newFixedThreadPool(2);

        CyclicBarrier barrier = new CyclicBarrier(2);

        try {

            // Pierwszy watek - wyslanie pytania
            Callable<Boolean> messageTask = () -> {

                barrier.await(10, TimeUnit.SECONDS);

                try {

                    chatService.sendQuestion(
                            meeting.getId(),
                            token,
                            "Ostatnie pytanie"
                    );

                    return true;

                } catch (IllegalStateException e) {

                    return false;
                }
            };

            // Drugi watek - zakonczenie czatu
            Callable<Boolean> endChatTask = () -> {

                barrier.await(10, TimeUnit.SECONDS);

                meetingService.endChat(
                        meeting.getId(),
                        meeting.getHostId()
                );

                return true;
            };

            // Uruchomienie obu operacji
            Future<Boolean> messageFuture =
                    executor.submit(messageTask);

            Future<Boolean> endChatFuture =
                    executor.submit(endChatTask);

            boolean messageSent =
                    messageFuture.get(15, TimeUnit.SECONDS);

            boolean chatEnded =
                    endChatFuture.get(15, TimeUnit.SECONDS);

            // Czat zawsze powinien zostac zakonczony
            assertTrue(chatEnded);

            Meeting updatedMeeting = meetingRepository
                    .findById(meeting.getId())
                    .orElseThrow();

            assertEquals(
                    MeetingStatus.SURVEY,
                    updatedMeeting.getStatus()
            );

            // Sprawdzenie liczby zapisanych wiadomosci
            int messageCount = messageRepository
                    .findByMeetingIdOrderByCreatedAtAsc(
                            meeting.getId()
                    ).size();

            if (messageSent) {
                assertEquals(1, messageCount);
            } else {
                assertEquals(0, messageCount);
            }

            // Po zakonczeniu czatu kolejna wiadomosc
            // musi zostac odrzucona
            assertThrows(IllegalStateException.class, () ->
                    chatService.sendQuestion(
                            meeting.getId(),
                            token,
                            "Wiadomosc po zakonczeniu"
                    )
            );

        } finally {

            executor.shutdownNow();

            assertTrue(executor.awaitTermination(
                    15, TimeUnit.SECONDS
            ));
        }
    }
    // Test 5 - rownoczesny odczyt historii
    @Test
    void shouldAllowConcurrentHistoryReading() throws Exception {

        Message question = chatService.sendQuestion(
                meeting.getId(),
                token,
                "Wspolne pytanie"
        );

        TransactionTemplate transaction =
                new TransactionTemplate(transactionManager);

        ExecutorService executor =
                Executors.newSingleThreadExecutor();

        try {

            transaction.executeWithoutResult(status -> {

                // Pierwszy uczestnik pobiera historie
                List<Message> firstHistory = chatService
                        .getMessagesForParticipant(
                                meeting.getId(), token
                        );

                // Drugi uczestnik pobiera historie
                // podczas trwania pierwszej transakcji
                Future<List<Message>> secondFuture =
                        executor.submit(() ->
                                chatService.getMessagesForParticipant(
                                        meeting.getId(), secondToken
                                )
                        );

                try {

                    List<Message> secondHistory =
                            secondFuture.get(10, TimeUnit.SECONDS);

                    assertEquals(1, firstHistory.size());
                    assertEquals(1, secondHistory.size());

                    assertEquals(question.getId(),
                            firstHistory.getFirst().getId());

                    assertEquals(question.getId(),
                            secondHistory.getFirst().getId());

                } catch (Exception e) {

                    throw new AssertionError(
                            "Rownoczesny odczyt historii nie powiodl sie",
                            e
                    );
                }
            });

        } finally {

            executor.shutdownNow();

            assertTrue(executor.awaitTermination(
                    15, TimeUnit.SECONDS
            ));
        }
    }
    // Sprawdzenie czy drugi watek oczekuje na blokade
    private void waitForDatabaseLock(int connectionId) {

        long deadline = System.nanoTime()
                + TimeUnit.SECONDS.toNanos(5);

        while (System.nanoTime() < deadline) {

            Boolean waiting = jdbcTemplate.queryForObject("""
                SELECT pg_backend_pid() =
                       ANY(pg_blocking_pids(?))
                """,
                    Boolean.class,
                    connectionId
            );

            if (Boolean.TRUE.equals(waiting)) {
                return;
            }

            try {

                Thread.sleep(20);

            } catch (InterruptedException e) {

                Thread.currentThread().interrupt();

                throw new IllegalStateException(
                        "Przerwano oczekiwanie na blokade", e
                );
            }
        }

        fail("Drugi watek nie oczekiwal na blokade w PostgreSQL");
    }
    // Proba odczytu historii podczas zmiany dostepu
    private void verifyHistoryAccessDuringUpdate(
            Runnable update,
            Class<? extends RuntimeException> expectedException)
            throws Exception {

        TransactionTemplate transaction =
                new TransactionTemplate(transactionManager);

        ExecutorService executor =
                Executors.newSingleThreadExecutor();

        CompletableFuture<Integer> connectionId =
                new CompletableFuture<>();

        try {

            Future<List<Message>> historyFuture =
                    transaction.execute(status -> {

                        // Zmiana stanu bez zakonczenia transakcji
                        update.run();

                        // Drugi watek probuje pobrac historie
                        Future<List<Message>> future =
                                executor.submit(() ->
                                        transaction.execute(readerStatus -> {

                                            Integer pid = jdbcTemplate
                                                    .queryForObject(
                                                            "SELECT pg_backend_pid()",
                                                            Integer.class
                                                    );

                                            connectionId.complete(pid);

                                            return chatService
                                                    .getMessagesForParticipant(
                                                            meeting.getId(),
                                                            token
                                                    );
                                        })
                                );

                        try {

                            int pid = connectionId.get(
                                    10, TimeUnit.SECONDS
                            );

                            waitForDatabaseLock(pid);

                        } catch (Exception e) {

                            throw new AssertionError(
                                    "Blad podczas sprawdzania blokady", e
                            );
                        }

                        return future;
                    });

            // Pierwsza transakcja zostala zatwierdzona
            assertNotNull(historyFuture);

            ExecutionException exception = assertThrows(
                    ExecutionException.class,
                    () -> historyFuture.get(10, TimeUnit.SECONDS)
            );

            assertInstanceOf(
                    expectedException,
                    exception.getCause()
            );

        } finally {

            executor.shutdownNow();

            assertTrue(executor.awaitTermination(
                    15, TimeUnit.SECONDS
            ));
        }
    }
    // Test 6 - odczyt podczas blokowania uczestnika
    @Test
    void shouldRejectHistoryDuringParticipantBlocking()
            throws Exception {

        chatService.sendQuestion(
                meeting.getId(),
                token,
                "Pytanie przed blokada"
        );

        verifyHistoryAccessDuringUpdate(
                () -> participantService.blockParticipant(
                        meeting.getId(),
                        anonymousId,
                        meeting.getHostId()
                ),
                SecurityException.class
        );
    }
    // Test 7 - odczyt podczas zakonczenia czatu
    @Test
    void shouldRejectHistoryDuringChatEnding()
            throws Exception {

        chatService.sendQuestion(
                meeting.getId(),
                token,
                "Pytanie przed zakonczeniem czatu"
        );

        verifyHistoryAccessDuringUpdate(
                () -> meetingService.endChat(
                        meeting.getId(),
                        meeting.getHostId()
                ),
                IllegalStateException.class
        );
    }
}