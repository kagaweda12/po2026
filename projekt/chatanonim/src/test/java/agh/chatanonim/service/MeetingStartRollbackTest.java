package agh.chatanonim.service;

import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;
import agh.chatanonim.model.Registration;
import agh.chatanonim.model.RegistrationStatus;
import agh.chatanonim.repository.AnonymousParticipantRepository;
import agh.chatanonim.repository.MeetingRepository;
import agh.chatanonim.repository.RegistrationRepository;
import org.junit.jupiter.api.AfterEach;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Import(MeetingStartServiceTest.TestConfig.class)
class MeetingStartRollbackTest {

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
    private TokenService tokenService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private UUID hostId;
    private Meeting meeting;

    @BeforeEach
    void setUp() {

        // Sprawdzenie, czy korzystamy z bazy testowej
        String database = jdbcTemplate.queryForObject(
                "SELECT current_database()", String.class
        );

        assertEquals("chatanonim_test", database);

        tokenDeliveryService.reset();

        hostId = UUID.randomUUID();

        meeting = new Meeting(
                "TEST_ROLLBACK_" + UUID.randomUUID(),
                hostId
        );

        meetingRepository.save(meeting);

        addAcceptedRegistration("student1@student.agh.edu.pl");
        addAcceptedRegistration("student2@student.agh.edu.pl");
        addAcceptedRegistration("student3@student.agh.edu.pl");
    }

    @AfterEach
    void cleanUp() {

        if (meeting != null &&
                meetingRepository.findById(meeting.getId()).isPresent()) {

            jdbcTemplate.queryForObject(
                    "SELECT test_support.cleanup_rollback_test(?)",
                    Object.class,
                    meeting.getId()
            );
        }

        tokenDeliveryService.reset();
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
    void shouldRollbackAndAllowRetryAfterDeliveryFailure() {

        // Pierwsza próba - awaria podczas drugiej wysyłki
        tokenDeliveryService.failAtAttempt(2);

        assertThrows(TokenDeliveryException.class, () ->
                meetingStartService.startMeeting(
                        meeting.getId(), hostId
                )
        );

        // Sprawdzenie liczby wysłanych wiadomości
        assertEquals(
                1,
                tokenDeliveryService.getSentTokens().size()
        );

        // Zapamiętanie tokenu z nieudanej próby
        String oldToken = tokenDeliveryService
                .getSentTokens().getFirst().token();

        // Sprawdzenie rzeczywistego rollbacku
        assertEquals(
                MeetingStatus.REGISTRATION,
                meetingRepository.findById(meeting.getId())
                        .orElseThrow().getStatus()
        );

        assertEquals(
                3,
                registrationRepository
                        .findByMeetingId(meeting.getId()).size()
        );

        assertTrue(
                anonymousParticipantRepository
                        .findByMeetingId(meeting.getId()).isEmpty()
        );

        // Ponowienie próby rozpoczęcia spotkania
        tokenDeliveryService.reset();

        meetingStartService.startMeeting(
                meeting.getId(), hostId
        );

        // Sprawdzenie poprawnego rozpoczęcia spotkania
        assertEquals(
                MeetingStatus.CHAT,
                meetingRepository.findById(meeting.getId())
                        .orElseThrow().getStatus()
        );

        // Sprawdzenie usunięcia zgłoszeń
        assertTrue(
                registrationRepository
                        .findByMeetingId(meeting.getId()).isEmpty()
        );

        // Sprawdzenie liczby anonimowych uczestników
        assertEquals(
                3,
                anonymousParticipantRepository
                        .findByMeetingId(meeting.getId()).size()
        );

        // Sprawdzenie liczby nowych wiadomości
        assertEquals(
                3,
                tokenDeliveryService.getSentTokens().size()
        );

        // Sprawdzenie nieważności starego tokenu
        String oldTokenHash = tokenService.hashToken(oldToken);

        assertTrue(
                anonymousParticipantRepository
                        .findByMeetingIdAndTokenHash(
                                meeting.getId(), oldTokenHash
                        ).isEmpty()
        );

        // Sprawdzenie poprawności wszystkich nowych tokenów
        for (var sentToken : tokenDeliveryService.getSentTokens()) {

            String tokenHash = tokenService.hashToken(
                    sentToken.token()
            );

            assertTrue(
                    anonymousParticipantRepository
                            .findByMeetingIdAndTokenHash(
                                    meeting.getId(), tokenHash
                            ).isPresent()
            );
        }
    }
}