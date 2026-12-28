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
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class SurveyCreationRollbackTest {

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

    private Meeting meeting;
    private UUID hostId;

    @BeforeEach
    void setUp() {

        // Kontrola bazy przed zapisaniem danych
        String database = jdbcTemplate.queryForObject(
                "SELECT current_database()",
                String.class
        );

        assertEquals("chatanonim_test", database);

        hostId = UUID.randomUUID();

        meeting = new Meeting(
                UUID.randomUUID(),
                "TEST_ROLLBACK_" + UUID.randomUUID(),
                hostId,
                MeetingStatus.CHAT
        );

        meetingRepository.save(meeting);
    }

    // Sprzatanie danych po tescie
    @AfterEach
    void cleanUp() {

        if (meeting != null &&
                meetingRepository
                        .findById(meeting.getId())
                        .isPresent()) {

            jdbcTemplate.queryForObject(
                    "SELECT test_support.cleanup_rollback_test(?)",
                    Object.class,
                    meeting.getId()
            );
        }
    }

    // Dodawanie aktywnego uczestnika
    private void addParticipant(int anonymousId) {

        String token = tokenService.generateToken();

        String tokenHash = tokenService.hashToken(token);

        jdbcTemplate.update("""
                INSERT INTO session.anonymous_participant (
                    meeting_id,
                    anonymous_id,
                    token_hash,
                    blocked
                )
                VALUES (?, ?, ?, FALSE)
                """,
                meeting.getId(),
                anonymousId,
                tokenHash
        );
    }

    @Test
    void shouldRollbackEndingChatWhenSurveyCreationFails() {

        addParticipant(1001);
        addParticipant(1002);

        // Utworzenie ankiety powodujacej konflikt
        Survey existingSurvey = new Survey(
                meeting.getId(),
                1001
        );

        surveyRepository.save(existingSurvey);

        // Proba ponownego utworzenia tej samej ankiety
        assertThrows(
                DuplicateKeyException.class,
                () -> meetingService.endChat(
                        meeting.getId(),
                        hostId
                )
        );

        // Sprawdzenie statusu po wycofaniu transakcji
        Meeting restoredMeeting = meetingRepository
                .findById(meeting.getId())
                .orElseThrow();

        assertEquals(
                MeetingStatus.CHAT,
                restoredMeeting.getStatus()
        );

        // Powinna pozostac tylko pierwotna ankieta
        List<Survey> surveys =
                surveyRepository.findByMeetingId(
                        meeting.getId()
                );

        assertEquals(1, surveys.size());

        assertEquals(
                1001,
                surveys.getFirst().getAnonymousId()
        );

        assertEquals(
                SurveyStatus.PENDING,
                surveys.getFirst().getStatus()
        );

        // Druga ankieta nie powinna istniec
        assertTrue(
                surveyRepository
                        .findByMeetingIdAndAnonymousId(
                                meeting.getId(),
                                1002
                        )
                        .isEmpty()
        );
    }
}