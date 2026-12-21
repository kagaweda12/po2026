package agh.chatanonim.repository;

import agh.chatanonim.model.AnonymousParticipant;
import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;
import agh.chatanonim.model.Survey;
import agh.chatanonim.model.SurveyStatus;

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
class SurveyRepositoryTest {

    @Autowired
    private SurveyRepository surveyRepository;

    @Autowired
    private MeetingRepository meetingRepository;

    @Autowired
    private AnonymousParticipantRepository participantRepository;

    private Meeting meeting;

    // Przygotowanie spotkania i dwoch uczestnikow
    @BeforeEach
    void setUp() {

        meeting = new Meeting("Testowe spotkanie",
                UUID.randomUUID());

        meetingRepository.save(meeting);

        meetingRepository.updateStatus(
                meeting.getId(), MeetingStatus.CHAT);

        AnonymousParticipant p1 =
                new AnonymousParticipant(
                        meeting.getId(), 1234, "a".repeat(64));

        AnonymousParticipant p2 =
                new AnonymousParticipant(
                        meeting.getId(), 5678, "b".repeat(64));

        participantRepository.save(p1);
        participantRepository.save(p2);

        // Przejscie do etapu ankiet
        meetingRepository.updateStatus(
                meeting.getId(), MeetingStatus.SURVEY);
    }

    // Test 1 - utworzenie i odczyt ankiety
    @Test
    void shouldSaveAndFindSurvey() {

        Survey survey = new Survey(meeting.getId(), 1234);

        surveyRepository.save(survey);

        Optional<Survey> result =
                surveyRepository.findByMeetingIdAndAnonymousId(
                        meeting.getId(), 1234);

        assertTrue(result.isPresent());

        assertEquals(meeting.getId(),
                result.get().getMeetingId());

        assertEquals(1234, result.get().getAnonymousId());
        assertEquals(SurveyStatus.PENDING,
                result.get().getStatus());

        assertNull(result.get().getScore());
        assertNull(result.get().getComment());
    }

    // Test 2 - wypelnienie ankiety
    @Test
    void shouldSubmitSurvey() {

        Survey survey = new Survey(meeting.getId(), 1234);

        surveyRepository.save(survey);

        survey.submit(85, "Bardzo dobre zajecia");

        surveyRepository.update(survey);

        Optional<Survey> result =
                surveyRepository.findByMeetingIdAndAnonymousId(
                        meeting.getId(), 1234);

        assertTrue(result.isPresent());

        assertEquals(85, result.get().getScore());

        assertEquals("Bardzo dobre zajecia",
                result.get().getComment());

        assertEquals(SurveyStatus.SUBMITTED,
                result.get().getStatus());
    }

    // Test 3 - pominiecie ankiety
    @Test
    void shouldSkipSurvey() {

        Survey survey = new Survey(meeting.getId(), 1234);

        surveyRepository.save(survey);

        survey.skip();

        surveyRepository.update(survey);

        Optional<Survey> result =
                surveyRepository.findByMeetingIdAndAnonymousId(
                        meeting.getId(), 1234);

        assertTrue(result.isPresent());

        assertEquals(SurveyStatus.SKIPPED,
                result.get().getStatus());

        assertNull(result.get().getScore());
        assertNull(result.get().getComment());
    }

    // Test 4 - sprawdzenie zakonczenia wszystkich ankiet
    @Test
    void shouldCheckIfAllSurveysAreCompleted() {

        Survey s1 = new Survey(meeting.getId(), 1234);
        Survey s2 = new Survey(meeting.getId(), 5678);

        surveyRepository.save(s1);
        surveyRepository.save(s2);

        List<Survey> surveys =
                surveyRepository.findByMeetingId(meeting.getId());

        assertEquals(2, surveys.size());

        // Obie ankiety oczekuja
        assertFalse(surveyRepository.areAllSurveysCompleted(
                meeting.getId()));

        // Pierwszy uczestnik wypelnia ankiete
        s1.submit(90, "Dobre zajecia");

        surveyRepository.update(s1);

        // Druga ankieta nadal oczekuje
        assertFalse(surveyRepository.areAllSurveysCompleted(
                meeting.getId()));

        // Drugi uczestnik pomija ankiete
        s2.skip();

        surveyRepository.update(s2);

        // Wszystkie ankiety zakonczone
        assertTrue(surveyRepository.areAllSurveysCompleted(
                meeting.getId()));
    }

    // Test 5 - zabezpieczenie przed ponownym glosowaniem
    @Test
    void shouldPreventSecondSubmission() {

        Survey survey = new Survey(meeting.getId(), 1234);

        surveyRepository.save(survey);

        // Pierwsza odpowiedz
        survey.submit(80, "Pierwsza odpowiedz");

        surveyRepository.update(survey);

        // Proba nadpisania odpowiedzi
        Survey secondSurvey =
                new Survey(meeting.getId(), 1234);

        secondSurvey.submit(20, "Druga odpowiedz");

        surveyRepository.update(secondSurvey);

        Optional<Survey> result =
                surveyRepository.findByMeetingIdAndAnonymousId(
                        meeting.getId(), 1234);

        assertTrue(result.isPresent());

        // Pierwsza odpowiedz powinna pozostac bez zmian
        assertEquals(80, result.get().getScore());

        assertEquals("Pierwsza odpowiedz",
                result.get().getComment());

        assertEquals(SurveyStatus.SUBMITTED,
                result.get().getStatus());
    }
}