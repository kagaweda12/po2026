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

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SurveyServiceTest {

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

    private UUID hostId;
    private Meeting meeting;

    private String firstToken;
    private String secondToken;
    private String blockedToken;

    @BeforeEach
    void setUp() {

        hostId = UUID.randomUUID();

        meeting = createMeeting();

        firstToken = addParticipant(
                meeting.getId(), 1001, null
        );

        secondToken = addParticipant(
                meeting.getId(), 1002, null
        );

        blockedToken = addParticipant(
                meeting.getId(), 1003, "SPAM"
        );

        // Zakonczenie czatu i utworzenie ankiet
        meetingService.endChat(meeting.getId(), hostId);
    }

    // Tworzenie spotkania testowego
    private Meeting createMeeting() {

        Meeting newMeeting = new Meeting(
                UUID.randomUUID(),
                "TEST_SURVEY_" + UUID.randomUUID(),
                hostId,
                MeetingStatus.CHAT
        );

        meetingRepository.save(newMeeting);

        return newMeeting;
    }

    // Dodawanie uczestnika i generowanie tokenu
    private String addParticipant(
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

        return token;
    }

    // Pobranie zapisanej ankiety z bazy
    private Survey getSavedSurvey(int anonymousId) {

        return surveyRepository
                .findByMeetingIdAndAnonymousId(
                        meeting.getId(),
                        anonymousId
                )
                .orElseThrow();
    }
    // 1. Pobranie wlasnej ankiety
    @Test
    void shouldGetOwnSurvey() {

        Survey survey = surveyService.getSurvey(
                meeting.getId(),
                firstToken
        );

        assertEquals(meeting.getId(), survey.getMeetingId());
        assertEquals(1001, survey.getAnonymousId());
        assertEquals(SurveyStatus.PENDING, survey.getStatus());

        assertNull(survey.getScore());
        assertNull(survey.getComment());
    }

    // 2. Wypelnienie ankiety
    @Test
    void shouldSubmitSurvey() {

        Survey survey = surveyService.submitSurvey(
                meeting.getId(),
                firstToken,
                85,
                "Dobry wyklad"
        );

        assertEquals(SurveyStatus.SUBMITTED, survey.getStatus());
        assertEquals(85, survey.getScore());
        assertEquals("Dobry wyklad", survey.getComment());

        // Kontrola zapisu w PostgreSQL
        Survey saved = getSavedSurvey(1001);

        assertEquals(SurveyStatus.SUBMITTED, saved.getStatus());
        assertEquals(85, saved.getScore());
        assertEquals("Dobry wyklad", saved.getComment());
    }

    // 3. Wypelnienie ankiety bez komentarza
    @Test
    void shouldSubmitSurveyWithoutComment() {

        surveyService.submitSurvey(
                meeting.getId(),
                firstToken,
                75,
                null
        );

        Survey saved = getSavedSurvey(1001);

        assertEquals(75, saved.getScore());
        assertNull(saved.getComment());
    }

    // 4. Pominiecie ankiety
    @Test
    void shouldSkipSurvey() {

        Survey survey = surveyService.skipSurvey(
                meeting.getId(),
                firstToken
        );

        assertEquals(SurveyStatus.SKIPPED, survey.getStatus());

        Survey saved = getSavedSurvey(1001);

        assertEquals(SurveyStatus.SKIPPED, saved.getStatus());
        assertNull(saved.getScore());
        assertNull(saved.getComment());
    }

    // 5. Pobranie wypelnionej ankiety
    @Test
    void shouldReadSubmittedSurvey() {

        surveyService.submitSurvey(
                meeting.getId(),
                firstToken,
                95,
                "Ciekawy temat"
        );

        Survey survey = surveyService.getSurvey(
                meeting.getId(),
                firstToken
        );

        assertEquals(SurveyStatus.SUBMITTED, survey.getStatus());
        assertEquals(95, survey.getScore());
        assertEquals("Ciekawy temat", survey.getComment());
    }
    // 6. Minimalna ocena
    @Test
    void shouldAcceptZeroScore() {

        surveyService.submitSurvey(
                meeting.getId(), firstToken, 0, null
        );

        assertEquals(0, getSavedSurvey(1001).getScore());
    }

    // 7. Maksymalna ocena
    @Test
    void shouldAcceptMaximumScore() {

        surveyService.submitSurvey(
                meeting.getId(), firstToken, 100, null
        );

        assertEquals(100, getSavedSurvey(1001).getScore());
    }

    // 8. Ujemna ocena
    @Test
    void shouldRejectNegativeScore() {

        assertThrows(
                IllegalArgumentException.class,
                () -> surveyService.submitSurvey(
                        meeting.getId(), firstToken, -1, null
                )
        );

        assertEquals(
                SurveyStatus.PENDING,
                getSavedSurvey(1001).getStatus()
        );
    }

    // 9. Ocena powyzej 100
    @Test
    void shouldRejectScoreAbove100() {

        assertThrows(
                IllegalArgumentException.class,
                () -> surveyService.submitSurvey(
                        meeting.getId(), firstToken, 101, null
                )
        );

        assertNull(getSavedSurvey(1001).getScore());
    }

    // 10. Brak oceny
    @Test
    void shouldRejectNullScore() {

        assertThrows(
                IllegalArgumentException.class,
                () -> surveyService.submitSurvey(
                        meeting.getId(), firstToken, null, null
                )
        );
    }

    // 11. Usuwanie spacji z komentarza
    @Test
    void shouldStripComment() {

        surveyService.submitSurvey(
                meeting.getId(),
                firstToken,
                90,
                "   Dobry wyklad   "
        );

        assertEquals(
                "Dobry wyklad",
                getSavedSurvey(1001).getComment()
        );
    }

    // 12. Zamiana pustego komentarza na null
    @Test
    void shouldConvertBlankCommentToNull() {

        surveyService.submitSurvey(
                meeting.getId(),
                firstToken,
                90,
                "   \n\t  "
        );

        assertNull(getSavedSurvey(1001).getComment());
    }

    // 13. Maksymalna dlugosc komentarza
    @Test
    void shouldAcceptMaximumCommentLength() {

        String comment = "a".repeat(2000);

        surveyService.submitSurvey(
                meeting.getId(),
                firstToken,
                80,
                comment
        );

        assertEquals(
                comment,
                getSavedSurvey(1001).getComment()
        );
    }

    // 14. Zbyt dlugi komentarz
    @Test
    void shouldRejectTooLongComment() {

        String comment = "a".repeat(2001);

        assertThrows(
                IllegalArgumentException.class,
                () -> surveyService.submitSurvey(
                        meeting.getId(),
                        firstToken,
                        80,
                        comment
                )
        );

        assertEquals(
                SurveyStatus.PENDING,
                getSavedSurvey(1001).getStatus()
        );
    }

    // 15. Polskie znaki w komentarzu
    @Test
    void shouldPreservePolishCharacters() {

        String comment = "Świetny wykład, dużo przykładów.";

        surveyService.submitSurvey(
                meeting.getId(),
                firstToken,
                100,
                comment
        );

        assertEquals(
                comment,
                getSavedSurvey(1001).getComment()
        );
    }
    // 16. Ponowne glosowanie
    @Test
    void shouldRejectSubmittingSurveyTwice() {

        surveyService.submitSurvey(
                meeting.getId(), firstToken, 80, "Pierwsza ocena"
        );

        assertThrows(
                IllegalStateException.class,
                () -> surveyService.submitSurvey(
                        meeting.getId(),
                        firstToken,
                        20,
                        "Druga ocena"
                )
        );

        Survey saved = getSavedSurvey(1001);

        assertEquals(80, saved.getScore());
        assertEquals("Pierwsza ocena", saved.getComment());
    }

    // 17. Ponowne pominiecie ankiety
    @Test
    void shouldRejectSkippingSurveyTwice() {

        surveyService.skipSurvey(
                meeting.getId(), firstToken
        );

        assertThrows(
                IllegalStateException.class,
                () -> surveyService.skipSurvey(
                        meeting.getId(), firstToken
                )
        );
    }

    // 18. Glosowanie po pominieciu ankiety
    @Test
    void shouldRejectSubmittingSkippedSurvey() {

        surveyService.skipSurvey(
                meeting.getId(), firstToken
        );

        assertThrows(
                IllegalStateException.class,
                () -> surveyService.submitSurvey(
                        meeting.getId(), firstToken, 90, null
                )
        );

        assertEquals(
                SurveyStatus.SKIPPED,
                getSavedSurvey(1001).getStatus()
        );
    }

    // 19. Pominiecie wypelnionej ankiety
    @Test
    void shouldRejectSkippingSubmittedSurvey() {

        surveyService.submitSurvey(
                meeting.getId(), firstToken, 90, null
        );

        assertThrows(
                IllegalStateException.class,
                () -> surveyService.skipSurvey(
                        meeting.getId(), firstToken
                )
        );

        assertEquals(
                SurveyStatus.SUBMITTED,
                getSavedSurvey(1001).getStatus()
        );

        assertEquals(90, getSavedSurvey(1001).getScore());
    }
    // 20. Niepoprawny format tokenu
    @Test
    void shouldRejectInvalidToken() {

        assertThrows(
                SecurityException.class,
                () -> surveyService.getSurvey(
                        meeting.getId(),
                        "invalid-token"
                )
        );
    }

    // 21. Poprawny format, ale nieistniejacy token
    @Test
    void shouldRejectUnknownToken() {

        String unknownToken = tokenService.generateToken();

        assertThrows(
                SecurityException.class,
                () -> surveyService.submitSurvey(
                        meeting.getId(),
                        unknownToken,
                        90,
                        null
                )
        );
    }

    // 22. Brak tokenu
    @Test
    void shouldRejectNullToken() {

        assertThrows(
                SecurityException.class,
                () -> surveyService.getSurvey(
                        meeting.getId(), null
                )
        );
    }

    // 23. Zablokowany uczestnik nie moze pobrac ankiety
    @Test
    void shouldRejectBlockedParticipantReadingSurvey() {

        assertThrows(
                SecurityException.class,
                () -> surveyService.getSurvey(
                        meeting.getId(), blockedToken
                )
        );
    }

    // 24. Zablokowany uczestnik nie moze glosowac
    @Test
    void shouldRejectBlockedParticipantSubmittingSurvey() {

        assertThrows(
                SecurityException.class,
                () -> surveyService.submitSurvey(
                        meeting.getId(),
                        blockedToken,
                        100,
                        null
                )
        );
    }

    // 25. Zablokowany uczestnik nie moze pominac ankiety
    @Test
    void shouldRejectBlockedParticipantSkippingSurvey() {

        assertThrows(
                SecurityException.class,
                () -> surveyService.skipSurvey(
                        meeting.getId(), blockedToken
                )
        );
    }

    // 26. Izolacja odpowiedzi uczestnikow
    @Test
    void shouldIsolateParticipantAnswers() {

        surveyService.submitSurvey(
                meeting.getId(),
                firstToken,
                95,
                "Pierwsza odpowiedz"
        );

        Survey secondSurvey = surveyService.getSurvey(
                meeting.getId(),
                secondToken
        );

        assertEquals(1002, secondSurvey.getAnonymousId());

        assertEquals(
                SurveyStatus.PENDING,
                secondSurvey.getStatus()
        );

        assertNull(secondSurvey.getScore());
        assertNull(secondSurvey.getComment());
    }

    // 27. Niezalezne glosowanie dwoch uczestnikow
    @Test
    void shouldAllowIndependentVoting() {

        surveyService.submitSurvey(
                meeting.getId(), firstToken, 90, "Pierwszy"
        );

        surveyService.submitSurvey(
                meeting.getId(), secondToken, 40, "Drugi"
        );

        Survey first = getSavedSurvey(1001);
        Survey second = getSavedSurvey(1002);

        assertEquals(90, first.getScore());
        assertEquals(40, second.getScore());

        assertEquals("Pierwszy", first.getComment());
        assertEquals("Drugi", second.getComment());
    }

    // 28. Token nie moze dzialac w innym spotkaniu
    @Test
    void shouldRejectTokenFromAnotherMeeting() {

        Meeting secondMeeting = createMeeting();

        addParticipant(secondMeeting.getId(), 1001, null);

        meetingService.endChat(secondMeeting.getId(), hostId);

        assertThrows(
                SecurityException.class,
                () -> surveyService.submitSurvey(
                        secondMeeting.getId(),
                        firstToken,
                        100,
                        null
                )
        );

        Survey unchanged = surveyRepository
                .findByMeetingIdAndAnonymousId(
                        secondMeeting.getId(), 1001
                )
                .orElseThrow();

        assertEquals(SurveyStatus.PENDING, unchanged.getStatus());
        assertNull(unchanged.getScore());
    }

    // 29. Nieistniejace spotkanie
    @Test
    void shouldRejectUnknownMeeting() {

        assertThrows(
                SecurityException.class,
                () -> surveyService.getSurvey(
                        UUID.randomUUID(),
                        firstToken
                )
        );
    }
    // 30. Glosowanie podczas aktywnego czatu
    @Test
    void shouldRejectVotingDuringChat() {

        Meeting activeMeeting = createMeeting();

        String token = addParticipant(
                activeMeeting.getId(),
                1234,
                null
        );

        assertThrows(
                IllegalStateException.class,
                () -> surveyService.submitSurvey(
                        activeMeeting.getId(),
                        token,
                        90,
                        null
                )
        );
    }

    // 31. Glosowanie po zakonczeniu spotkania
    @Test
    void shouldRejectVotingAfterMeetingFinished() {

        surveyService.finishMeeting(
                meeting.getId(), hostId
        );

        assertThrows(
                SecurityException.class,
                () -> surveyService.submitSurvey(
                        meeting.getId(),
                        firstToken,
                        90,
                        null
                )
        );

        assertNull(getSavedSurvey(1001).getScore());
    }

    // 32. Odczyt ankiety po zakonczeniu spotkania
    @Test
    void shouldRejectReadingSurveyAfterMeetingFinished() {

        surveyService.finishMeeting(
                meeting.getId(), hostId
        );

        assertThrows(
                SecurityException.class,
                () -> surveyService.getSurvey(
                        meeting.getId(),
                        firstToken
                )
        );
    }
    // 33. Poczatkowy postep ankiety
    @Test
    void shouldReturnInitialSurveyProgress() {

        var progress = surveyService.getSurveyProgress(
                meeting.getId(), hostId
        );

        assertEquals(meeting.getId(), progress.meetingId());

        assertEquals(2, progress.total());
        assertEquals(0, progress.submitted());
        assertEquals(0, progress.skipped());
        assertEquals(2, progress.pending());
    }

    // 34. Postep po oddaniu jednego glosu
    @Test
    void shouldUpdateProgressAfterSubmission() {

        surveyService.submitSurvey(
                meeting.getId(), firstToken, 80, null
        );

        var progress = surveyService.getSurveyProgress(
                meeting.getId(), hostId
        );

        assertEquals(2, progress.total());
        assertEquals(1, progress.submitted());
        assertEquals(0, progress.skipped());
        assertEquals(1, progress.pending());
    }

    // 35. Postep po pominieciu ankiety
    @Test
    void shouldUpdateProgressAfterSkipping() {

        surveyService.skipSurvey(
                meeting.getId(), firstToken
        );

        var progress = surveyService.getSurveyProgress(
                meeting.getId(), hostId
        );

        assertEquals(2, progress.total());
        assertEquals(0, progress.submitted());
        assertEquals(1, progress.skipped());
        assertEquals(1, progress.pending());
    }

    // 36. Wszystkie ankiety rozliczone
    @Test
    void shouldReturnCompletedProgress() {

        surveyService.submitSurvey(
                meeting.getId(), firstToken, 90, null
        );

        surveyService.skipSurvey(
                meeting.getId(), secondToken
        );

        var progress = surveyService.getSurveyProgress(
                meeting.getId(), hostId
        );

        assertEquals(2, progress.total());
        assertEquals(1, progress.submitted());
        assertEquals(1, progress.skipped());
        assertEquals(0, progress.pending());
    }

    // 37. Brak uprawnien innego prowadzacego
    @Test
    void shouldRejectProgressForDifferentHost() {

        UUID anotherHost = UUID.randomUUID();

        assertThrows(
                SecurityException.class,
                () -> surveyService.getSurveyProgress(
                        meeting.getId(), anotherHost
                )
        );
    }

    // 38. Brak identyfikatora prowadzacego
    @Test
    void shouldRejectProgressForNullHost() {

        assertThrows(
                SecurityException.class,
                () -> surveyService.getSurveyProgress(
                        meeting.getId(), null
                )
        );
    }

    // 39. Postep niedostepny podczas czatu
    @Test
    void shouldRejectProgressDuringChat() {

        Meeting activeMeeting = createMeeting();

        assertThrows(
                IllegalStateException.class,
                () -> surveyService.getSurveyProgress(
                        activeMeeting.getId(), hostId
                )
        );
    }

    // 40. Obcy prowadzacy nie moze sprawdzic stanu czatu
    @Test
    void shouldCheckHostBeforeSurveyStatus() {

        Meeting activeMeeting = createMeeting();

        assertThrows(
                SecurityException.class,
                () -> surveyService.getSurveyProgress(
                        activeMeeting.getId(),
                        UUID.randomUUID()
                )
        );
    }
    // 41. Poprawne obliczenie sredniej
    @Test
    void shouldCalculateAverageScore() {

        surveyService.submitSurvey(
                meeting.getId(), firstToken, 80, null
        );

        surveyService.submitSurvey(
                meeting.getId(), secondToken, 90, null
        );

        var results = surveyService.getSurveyResults(
                meeting.getId(), hostId
        );

        assertEquals(meeting.getId(), results.meetingId());
        assertEquals(2, results.submitted());
        assertEquals(85.0, results.averageScore());
    }

    // 42. Srednia z ocen skrajnych
    @Test
    void shouldCalculateAverageForExtremeScores() {

        surveyService.submitSurvey(
                meeting.getId(), firstToken, 0, null
        );

        surveyService.submitSurvey(
                meeting.getId(), secondToken, 100, null
        );

        var results = surveyService.getSurveyResults(
                meeting.getId(), hostId
        );

        assertEquals(50.0, results.averageScore());
    }

    // 43. Srednia z czescia dziesietna
    @Test
    void shouldCalculateDecimalAverage() {

        surveyService.submitSurvey(
                meeting.getId(), firstToken, 81, null
        );

        surveyService.submitSurvey(
                meeting.getId(), secondToken, 90, null
        );

        var results = surveyService.getSurveyResults(
                meeting.getId(), hostId
        );

        assertEquals(85.5, results.averageScore());
    }

    // 44. Pominieta ankieta nie zmienia sredniej
    @Test
    void shouldExcludeSkippedSurveysFromAverage() {

        surveyService.submitSurvey(
                meeting.getId(), firstToken, 90, null
        );

        surveyService.skipSurvey(
                meeting.getId(), secondToken
        );

        var results = surveyService.getSurveyResults(
                meeting.getId(), hostId
        );

        assertEquals(1, results.submitted());
        assertEquals(90.0, results.averageScore());
    }

    // 45. Wszystkie ankiety pominiete
    @Test
    void shouldReturnNullAverageWhenAllSurveysSkipped() {

        surveyService.skipSurvey(
                meeting.getId(), firstToken
        );

        surveyService.skipSurvey(
                meeting.getId(), secondToken
        );

        var results = surveyService.getSurveyResults(
                meeting.getId(), hostId
        );

        assertEquals(0, results.submitted());
        assertNull(results.averageScore());
        assertTrue(results.comments().isEmpty());
    }

    // 46. Wszystkie oceny rowne zero
    @Test
    void shouldReturnZeroAverageForZeroScores() {

        surveyService.submitSurvey(
                meeting.getId(), firstToken, 0, null
        );

        surveyService.submitSurvey(
                meeting.getId(), secondToken, 0, null
        );

        var results = surveyService.getSurveyResults(
                meeting.getId(), hostId
        );

        assertEquals(2, results.submitted());
        assertEquals(0.0, results.averageScore());
    }

    // 47. Zaokraglenie sredniej do dwoch miejsc
    @Test
    void shouldRoundAverageToTwoDecimalPlaces() {

        Meeting anotherMeeting = createMeeting();

        String token1 = addParticipant(
                anotherMeeting.getId(), 2001, null
        );

        String token2 = addParticipant(
                anotherMeeting.getId(), 2002, null
        );

        String token3 = addParticipant(
                anotherMeeting.getId(), 2003, null
        );

        meetingService.endChat(
                anotherMeeting.getId(), hostId
        );

        surveyService.submitSurvey(
                anotherMeeting.getId(), token1, 100, null
        );

        surveyService.submitSurvey(
                anotherMeeting.getId(), token2, 100, null
        );

        surveyService.submitSurvey(
                anotherMeeting.getId(), token3, 0, null
        );

        var results = surveyService.getSurveyResults(
                anotherMeeting.getId(), hostId
        );

        assertEquals(3, results.submitted());
        assertEquals(66.67, results.averageScore(), 0.0001);
    }
    // 48. Pobranie wszystkich komentarzy
    @Test
    void shouldReturnAllComments() {

        surveyService.submitSurvey(
                meeting.getId(), firstToken, 80, "Pierwszy"
        );

        surveyService.submitSurvey(
                meeting.getId(), secondToken, 90, "Drugi"
        );

        var results = surveyService.getSurveyResults(
                meeting.getId(), hostId
        );

        assertEquals(2, results.comments().size());

        assertTrue(results.comments().contains("Pierwszy"));
        assertTrue(results.comments().contains("Drugi"));
    }

    // 49. Pomijanie pustych komentarzy
    @Test
    void shouldExcludeBlankCommentsFromResults() {

        surveyService.submitSurvey(
                meeting.getId(), firstToken, 80, "   "
        );

        surveyService.submitSurvey(
                meeting.getId(), secondToken, 90, "Komentarz"
        );

        var results = surveyService.getSurveyResults(
                meeting.getId(), hostId
        );

        assertEquals(1, results.comments().size());

        assertEquals(
                "Komentarz",
                results.comments().getFirst()
        );
    }

    // 50. Brak komentarzy
    @Test
    void shouldReturnEmptyCommentList() {

        surveyService.submitSurvey(
                meeting.getId(), firstToken, 80, null
        );

        surveyService.submitSurvey(
                meeting.getId(), secondToken, 90, null
        );

        var results = surveyService.getSurveyResults(
                meeting.getId(), hostId
        );

        assertTrue(results.comments().isEmpty());
    }

    // 51. Brak wynikow podczas trwajacego glosowania
    @Test
    void shouldRejectResultsWhileSurveyIsPending() {

        surveyService.submitSurvey(
                meeting.getId(), firstToken, 90, null
        );

        assertThrows(
                IllegalStateException.class,
                () -> surveyService.getSurveyResults(
                        meeting.getId(), hostId
                )
        );
    }

    // 52. Brak wynikow przed pierwszym glosem
    @Test
    void shouldRejectResultsBeforeVoting() {

        assertThrows(
                IllegalStateException.class,
                () -> surveyService.getSurveyResults(
                        meeting.getId(), hostId
                )
        );
    }

    // 53. Brak dostepu do wynikow innego prowadzacego
    @Test
    void shouldRejectResultsForDifferentHost() {

        surveyService.skipSurvey(
                meeting.getId(), firstToken
        );

        surveyService.skipSurvey(
                meeting.getId(), secondToken
        );

        assertThrows(
                SecurityException.class,
                () -> surveyService.getSurveyResults(
                        meeting.getId(),
                        UUID.randomUUID()
                )
        );
    }

    // 54. Wyniki niedostepne podczas czatu
    @Test
    void shouldRejectResultsDuringChat() {

        Meeting activeMeeting = createMeeting();

        assertThrows(
                IllegalStateException.class,
                () -> surveyService.getSurveyResults(
                        activeMeeting.getId(), hostId
                )
        );
    }
    // 55. Poprawne zakonczenie spotkania
    @Test
    void shouldFinishMeeting() {

        surveyService.finishMeeting(
                meeting.getId(), hostId
        );

        Meeting saved = meetingRepository
                .findById(meeting.getId())
                .orElseThrow();

        assertEquals(
                MeetingStatus.FINISHED,
                saved.getStatus()
        );
    }

    // 56. Zakonczenie przez innego prowadzacego
    @Test
    void shouldRejectFinishingByDifferentHost() {

        assertThrows(
                SecurityException.class,
                () -> surveyService.finishMeeting(
                        meeting.getId(),
                        UUID.randomUUID()
                )
        );

        Meeting saved = meetingRepository
                .findById(meeting.getId())
                .orElseThrow();

        assertEquals(
                MeetingStatus.SURVEY,
                saved.getStatus()
        );
    }

    // 57. Ponowne zakonczenie spotkania
    @Test
    void shouldRejectFinishingMeetingTwice() {

        surveyService.finishMeeting(
                meeting.getId(), hostId
        );

        assertThrows(
                IllegalStateException.class,
                () -> surveyService.finishMeeting(
                        meeting.getId(), hostId
                )
        );
    }

    // 58. Zakonczenie spotkania podczas czatu
    @Test
    void shouldRejectFinishingDuringChat() {

        Meeting activeMeeting = createMeeting();

        assertThrows(
                IllegalStateException.class,
                () -> surveyService.finishMeeting(
                        activeMeeting.getId(), hostId
                )
        );

        Meeting saved = meetingRepository
                .findById(activeMeeting.getId())
                .orElseThrow();

        assertEquals(MeetingStatus.CHAT, saved.getStatus());
    }

    // 59. Wyniki po wymuszonym zakonczeniu
    @Test
    void shouldReturnResultsAfterEarlyFinish() {

        surveyService.submitSurvey(
                meeting.getId(),
                firstToken,
                85,
                "Dobry wyklad"
        );

        surveyService.finishMeeting(
                meeting.getId(), hostId
        );

        var results = surveyService.getSurveyResults(
                meeting.getId(), hostId
        );

        assertEquals(1, results.submitted());
        assertEquals(85.0, results.averageScore());

        assertEquals(
                "Dobry wyklad",
                results.comments().getFirst()
        );

        assertEquals(
                SurveyStatus.PENDING,
                getSavedSurvey(1002).getStatus()
        );
    }

    // 60. Zakonczenie bez zadnych odpowiedzi
    @Test
    void shouldFinishMeetingWithoutAnyAnswers() {

        surveyService.finishMeeting(
                meeting.getId(), hostId
        );

        var results = surveyService.getSurveyResults(
                meeting.getId(), hostId
        );

        assertEquals(0, results.submitted());
        assertNull(results.averageScore());
        assertTrue(results.comments().isEmpty());
    }

    // 61. Postep niedostepny po zakonczeniu
    @Test
    void shouldRejectProgressAfterMeetingFinished() {

        surveyService.finishMeeting(
                meeting.getId(), hostId
        );

        assertThrows(
                IllegalStateException.class,
                () -> surveyService.getSurveyProgress(
                        meeting.getId(), hostId
                )
        );
    }

    // 62. Zachowanie odpowiedzi do czasu utworzenia raportu
    @Test
    void shouldPreserveAnswersAfterMeetingFinished() {

        surveyService.submitSurvey(
                meeting.getId(), firstToken, 95, "Komentarz"
        );

        surveyService.skipSurvey(
                meeting.getId(), secondToken
        );

        surveyService.finishMeeting(
                meeting.getId(), hostId
        );

        Survey first = getSavedSurvey(1001);
        Survey second = getSavedSurvey(1002);

        assertEquals(SurveyStatus.SUBMITTED, first.getStatus());
        assertEquals(95, first.getScore());
        assertEquals("Komentarz", first.getComment());

        assertEquals(SurveyStatus.SKIPPED, second.getStatus());
    }
}