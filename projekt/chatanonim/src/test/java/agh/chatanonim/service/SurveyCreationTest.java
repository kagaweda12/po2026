package agh.chatanonim.service;

import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;
import agh.chatanonim.model.Survey;
import agh.chatanonim.model.SurveyStatus;

import agh.chatanonim.repository.MeetingRepository;
import agh.chatanonim.repository.SurveyRepository;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SurveyCreationTest {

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

    private UUID hostId;
    private Meeting meeting;

    @BeforeEach
    void setUp() {

        hostId = UUID.randomUUID();

        meeting = createMeeting(MeetingStatus.CHAT);
    }

    // Tworzenie spotkania testowego
    private Meeting createMeeting(MeetingStatus status) {

        Meeting newMeeting = new Meeting(
                UUID.randomUUID(),
                "TEST_SURVEY_" + UUID.randomUUID(),
                hostId,
                status
        );

        meetingRepository.save(newMeeting);

        return newMeeting;
    }

    // Dodawanie anonimowego uczestnika
    private void addParticipant(
            UUID meetingId,
            int anonymousId,
            String blockReason) {

        String token = tokenService.generateToken();

        String tokenHash = tokenService.hashToken(token);

        jdbcTemplate.update("""
                INSERT INTO session.anonymous_participant (
                    meeting_id,
                    anonymous_id,
                    token_hash,
                    blocked,
                    block_reason
                )
                VALUES (?, ?, ?, ?, ?)
                """,
                meetingId,
                anonymousId,
                tokenHash,
                blockReason != null,
                blockReason
        );
    }

    // 1. Automatyczne utworzenie ankiety
    @Test
    void shouldCreateSurveyAfterEndingChat() {

        addParticipant(meeting.getId(), 1234, null);

        meetingService.endChat(meeting.getId(), hostId);

        Meeting updatedMeeting = meetingRepository
                .findById(meeting.getId())
                .orElseThrow();

        assertEquals(
                MeetingStatus.SURVEY,
                updatedMeeting.getStatus()
        );

        List<Survey> surveys =
                surveyRepository.findByMeetingId(
                        meeting.getId()
                );

        assertEquals(1, surveys.size());

        assertEquals(
                1234,
                surveys.getFirst().getAnonymousId()
        );
    }

    // 2. Ankiety dla wielu uczestnikow
    @Test
    void shouldCreateSurveyForEveryActiveParticipant() {

        addParticipant(meeting.getId(), 1001, null);
        addParticipant(meeting.getId(), 1002, null);
        addParticipant(meeting.getId(), 1003, null);

        meetingService.endChat(meeting.getId(), hostId);

        List<Survey> surveys =
                surveyRepository.findByMeetingId(
                        meeting.getId()
                );

        assertEquals(3, surveys.size());

        List<Integer> ids = surveys.stream()
                .map(Survey::getAnonymousId)
                .sorted()
                .toList();

        assertEquals(
                List.of(1001, 1002, 1003),
                ids
        );
    }

    // 3. Pominiecie uczestnika zablokowanego recznie
    @Test
    void shouldExcludeManuallyBlockedParticipant() {

        addParticipant(meeting.getId(), 1001, null);
        addParticipant(meeting.getId(), 1002, "MANUAL");

        meetingService.endChat(meeting.getId(), hostId);

        List<Survey> surveys =
                surveyRepository.findByMeetingId(
                        meeting.getId()
                );

        assertEquals(1, surveys.size());

        assertEquals(
                1001,
                surveys.getFirst().getAnonymousId()
        );
    }

    // 4. Pominiecie uczestnika zablokowanego za spam
    @Test
    void shouldExcludeParticipantBlockedForSpam() {

        addParticipant(meeting.getId(), 1001, null);
        addParticipant(meeting.getId(), 1002, "SPAM");

        meetingService.endChat(meeting.getId(), hostId);

        List<Survey> surveys =
                surveyRepository.findByMeetingId(
                        meeting.getId()
                );

        assertEquals(1, surveys.size());

        assertEquals(
                1001,
                surveys.getFirst().getAnonymousId()
        );
    }

    // 5. Wszyscy uczestnicy zablokowani
    @Test
    void shouldAllowEndingChatWhenEveryoneIsBlocked() {

        addParticipant(meeting.getId(), 1001, "SPAM");
        addParticipant(meeting.getId(), 1002, "MANUAL");

        meetingService.endChat(meeting.getId(), hostId);

        List<Survey> surveys =
                surveyRepository.findByMeetingId(
                        meeting.getId()
                );

        assertTrue(surveys.isEmpty());

        Meeting updatedMeeting = meetingRepository
                .findById(meeting.getId())
                .orElseThrow();

        assertEquals(
                MeetingStatus.SURVEY,
                updatedMeeting.getStatus()
        );
    }

    // 6. Izolacja roznych spotkan
    @Test
    void shouldCreateSurveysOnlyForSelectedMeeting() {

        Meeting secondMeeting =
                createMeeting(MeetingStatus.CHAT);

        // Ten sam numer uczestnika w dwoch spotkaniach
        addParticipant(meeting.getId(), 1234, null);
        addParticipant(secondMeeting.getId(), 1234, null);

        meetingService.endChat(meeting.getId(), hostId);

        assertEquals(
                1,
                surveyRepository
                        .findByMeetingId(meeting.getId())
                        .size()
        );

        assertTrue(
                surveyRepository
                        .findByMeetingId(secondMeeting.getId())
                        .isEmpty()
        );

        Meeting unchangedMeeting = meetingRepository
                .findById(secondMeeting.getId())
                .orElseThrow();

        assertEquals(
                MeetingStatus.CHAT,
                unchangedMeeting.getStatus()
        );
    }

    // 7. Poczatkowy stan ankiety
    @Test
    void shouldCreatePendingSurveyWithoutAnswers() {

        addParticipant(meeting.getId(), 1234, null);

        meetingService.endChat(meeting.getId(), hostId);

        Survey survey = surveyRepository
                .findByMeetingIdAndAnonymousId(
                        meeting.getId(),
                        1234
                )
                .orElseThrow();

        assertEquals(meeting.getId(), survey.getMeetingId());
        assertEquals(1234, survey.getAnonymousId());

        assertEquals(
                SurveyStatus.PENDING,
                survey.getStatus()
        );

        assertNull(survey.getScore());
        assertNull(survey.getComment());
    }

    // 8. Ponowne zakonczenie czatu
    @Test
    void shouldRejectEndingChatTwice() {

        addParticipant(meeting.getId(), 1234, null);

        meetingService.endChat(meeting.getId(), hostId);

        assertThrows(
                IllegalStateException.class,
                () -> meetingService.endChat(
                        meeting.getId(),
                        hostId
                )
        );

        assertEquals(
                1,
                surveyRepository
                        .findByMeetingId(meeting.getId())
                        .size()
        );
    }

    // 9. Inny prowadzacy nie moze zakonczyc czatu
    @Test
    void shouldRejectDifferentHost() {

        addParticipant(meeting.getId(), 1234, null);

        UUID anotherHostId = UUID.randomUUID();

        assertThrows(
                SecurityException.class,
                () -> meetingService.endChat(
                        meeting.getId(),
                        anotherHostId
                )
        );

        assertTrue(
                surveyRepository
                        .findByMeetingId(meeting.getId())
                        .isEmpty()
        );

        Meeting unchangedMeeting = meetingRepository
                .findById(meeting.getId())
                .orElseThrow();

        assertEquals(
                MeetingStatus.CHAT,
                unchangedMeeting.getStatus()
        );
    }

    // 10. Spotkanie nadal w fazie rejestracji
    @Test
    void shouldRejectEndingChatDuringRegistration() {

        Meeting registrationMeeting =
                createMeeting(MeetingStatus.REGISTRATION);

        assertThrows(
                IllegalStateException.class,
                () -> meetingService.endChat(
                        registrationMeeting.getId(),
                        hostId
                )
        );

        assertTrue(
                surveyRepository
                        .findByMeetingId(
                                registrationMeeting.getId()
                        )
                        .isEmpty()
        );

        Meeting unchangedMeeting = meetingRepository
                .findById(registrationMeeting.getId())
                .orElseThrow();

        assertEquals(
                MeetingStatus.REGISTRATION,
                unchangedMeeting.getStatus()
        );
    }
}