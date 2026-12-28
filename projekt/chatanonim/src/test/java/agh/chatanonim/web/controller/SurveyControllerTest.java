package agh.chatanonim.web.controller;

import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;
import agh.chatanonim.model.Survey;
import agh.chatanonim.model.SurveyStatus;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

import agh.chatanonim.repository.MeetingRepository;
import agh.chatanonim.repository.SurveyRepository;

import agh.chatanonim.service.MeetingService;
import agh.chatanonim.service.SurveyService;
import agh.chatanonim.service.TokenService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class SurveyControllerTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private MeetingService meetingService;

    @Autowired
    private SurveyService surveyService;

    @Autowired
    private MeetingRepository meetingRepository;

    @Autowired
    private SurveyRepository surveyRepository;

    @Autowired
    private TokenService tokenService;

    @Autowired
    private JdbcTemplate jdbcTemplate;

    private MockMvc mockMvc;

    private UUID hostId;
    private Meeting meeting;

    private String firstToken;
    private String secondToken;
    private String blockedToken;

    private String surveyUrl;

    @BeforeEach
    void setUp() {

        // Przygotowanie srodowiska HTTP
        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();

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

        meetingService.endChat(
                meeting.getId(), hostId
        );

        surveyUrl = "/api/meetings/"
                + meeting.getId()
                + "/survey";
    }

    // Tworzenie spotkania testowego
    private Meeting createMeeting() {

        Meeting newMeeting = new Meeting(
                UUID.randomUUID(),
                "TEST_SURVEY_API_" + UUID.randomUUID(),
                hostId,
                MeetingStatus.CHAT
        );

        meetingRepository.save(newMeeting);

        return newMeeting;
    }

    // Dodawanie anonimowego uczestnika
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

    // Przygotowanie naglowka Authorization
    private String bearer(String token) {

        return "Bearer " + token;
    }

    // Pobranie zapisanej ankiety
    private Survey getSavedSurvey(int anonymousId) {

        return surveyRepository
                .findByMeetingIdAndAnonymousId(
                        meeting.getId(),
                        anonymousId
                )
                .orElseThrow();
    }
    // 1. Pobranie aktywnej ankiety
    @Test
    void shouldReturnPendingSurvey() throws Exception {

        mockMvc.perform(
                        get(surveyUrl)
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(firstToken)
                                )
                )
                .andExpect(status().isOk())
                .andExpect(content().contentTypeCompatibleWith(
                        MediaType.APPLICATION_JSON
                ))
                .andExpect(jsonPath("$.meetingId")
                        .value(meeting.getId().toString()))
                .andExpect(jsonPath("$.status")
                        .value("PENDING"))
                .andExpect(jsonPath("$.score").isEmpty())
                .andExpect(jsonPath("$.comment").isEmpty());
    }

    // 2. Brak tokenu
    @Test
    void shouldRejectMissingAuthorization() throws Exception {

        mockMvc.perform(get(surveyUrl))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.code")
                        .value("ACCESS_DENIED"));
    }

    // 3. Niepoprawny format naglowka
    @Test
    void shouldRejectInvalidAuthorizationFormat()
            throws Exception {

        mockMvc.perform(
                        get(surveyUrl)
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        "Basic " + firstToken
                                )
                )
                .andExpect(status().isForbidden());
    }

    // 4. Pusty token
    @Test
    void shouldRejectEmptyBearerToken() throws Exception {

        mockMvc.perform(
                        get(surveyUrl)
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        "Bearer "
                                )
                )
                .andExpect(status().isForbidden());
    }

    // 5. Niepoprawny token
    @Test
    void shouldRejectInvalidToken() throws Exception {

        mockMvc.perform(
                        get(surveyUrl)
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer("invalid-token")
                                )
                )
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code")
                        .value("ACCESS_DENIED"));
    }

    // 6. Nieznany token o poprawnym formacie
    @Test
    void shouldRejectUnknownToken() throws Exception {

        String unknownToken = tokenService.generateToken();

        mockMvc.perform(
                        get(surveyUrl)
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(unknownToken)
                                )
                )
                .andExpect(status().isForbidden());
    }

    // 7. Zablokowany uczestnik
    @Test
    void shouldRejectBlockedParticipant() throws Exception {

        mockMvc.perform(
                        get(surveyUrl)
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(blockedToken)
                                )
                )
                .andExpect(status().isForbidden());
    }

    // 8. Niepoprawny identyfikator spotkania
    @Test
    void shouldRejectInvalidMeetingId() throws Exception {

        mockMvc.perform(
                        get("/api/meetings/invalid-id/survey")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(firstToken)
                                )
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("INVALID_REQUEST"));
    }

    // 9. Nieistniejace spotkanie
    @Test
    void shouldRejectUnknownMeeting() throws Exception {

        String url = "/api/meetings/"
                + UUID.randomUUID()
                + "/survey";

        mockMvc.perform(
                        get(url)
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(firstToken)
                                )
                )
                .andExpect(status().isForbidden());
    }

    // 10. Zakaz przechowywania odpowiedzi w cache
    @Test
    void shouldDisableResponseCaching() throws Exception {

        mockMvc.perform(
                        get(surveyUrl)
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(firstToken)
                                )
                )
                .andExpect(status().isOk())
                .andExpect(header().string(
                        HttpHeaders.CACHE_CONTROL,
                        "no-store"
                ));
    }
    // 11. Poprawne wyslanie ankiety
    @Test
    void shouldSubmitSurvey() throws Exception {

        String json = """
                {
                    "score": 85,
                    "comment": "Dobry wyklad"
                }
                """;

        mockMvc.perform(
                        post(surveyUrl + "/submit")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(firstToken)
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status")
                        .value("SUBMITTED"))
                .andExpect(jsonPath("$.score").value(85))
                .andExpect(jsonPath("$.comment")
                        .value("Dobry wyklad"));

        Survey saved = getSavedSurvey(1001);

        assertEquals(SurveyStatus.SUBMITTED, saved.getStatus());
        assertEquals(85, saved.getScore());
        assertEquals("Dobry wyklad", saved.getComment());
    }

    // 12. Wyslanie ankiety bez komentarza
    @Test
    void shouldSubmitSurveyWithoutComment()
            throws Exception {

        String json = """
                {
                    "score": 75
                }
                """;

        mockMvc.perform(
                        post(surveyUrl + "/submit")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(firstToken)
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.score").value(75))
                .andExpect(jsonPath("$.comment").isEmpty());

        assertNull(getSavedSurvey(1001).getComment());
    }

    // 13. Ujemna ocena
    @Test
    void shouldRejectNegativeScore() throws Exception {

        String json = """
                {
                    "score": -1
                }
                """;

        mockMvc.perform(
                        post(surveyUrl + "/submit")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(firstToken)
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("VALIDATION_ERROR"));

        assertEquals(
                SurveyStatus.PENDING,
                getSavedSurvey(1001).getStatus()
        );
    }

    // 14. Ocena powyzej 100
    @Test
    void shouldRejectScoreAbove100() throws Exception {

        String json = """
                {
                    "score": 101
                }
                """;

        mockMvc.perform(
                        post(surveyUrl + "/submit")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(firstToken)
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("VALIDATION_ERROR"));
    }

    // 15. Brak oceny
    @Test
    void shouldRejectMissingScore() throws Exception {

        String json = """
                {
                    "comment": "Sam komentarz"
                }
                """;

        mockMvc.perform(
                        post(surveyUrl + "/submit")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(firstToken)
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("VALIDATION_ERROR"));
    }

    // 16. Niepoprawny JSON
    @Test
    void shouldRejectMalformedJson() throws Exception {

        String json = "{\"score\": 80";

        mockMvc.perform(
                        post(surveyUrl + "/submit")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(firstToken)
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("INVALID_REQUEST"));
    }

    // 17. Zbyt dlugi komentarz
    @Test
    void shouldRejectTooLongComment() throws Exception {

        String json = """
                {
                    "score": 80,
                    "comment": "%s"
                }
                """.formatted("a".repeat(2001));

        mockMvc.perform(
                        post(surveyUrl + "/submit")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(firstToken)
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("VALIDATION_ERROR"));
    }

    // 18. Ponowne glosowanie
    @Test
    void shouldRejectSecondSubmission() throws Exception {

        surveyService.submitSurvey(
                meeting.getId(), firstToken, 80, null
        );

        String json = """
                {
                    "score": 20
                }
                """;

        mockMvc.perform(
                        post(surveyUrl + "/submit")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(firstToken)
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code")
                        .value("INVALID_STATE"));

        assertEquals(80, getSavedSurvey(1001).getScore());
    }
    // 19. Poprawne pominiecie ankiety
    @Test
    void shouldSkipSurvey() throws Exception {

        mockMvc.perform(
                        post(surveyUrl + "/skip")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(firstToken)
                                )
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status")
                        .value("SKIPPED"))
                .andExpect(jsonPath("$.score").isEmpty())
                .andExpect(jsonPath("$.comment").isEmpty());

        Survey saved = getSavedSurvey(1001);

        assertEquals(SurveyStatus.SKIPPED, saved.getStatus());
        assertNull(saved.getScore());
        assertNull(saved.getComment());
    }

    // 20. Ponowne pominiecie ankiety
    @Test
    void shouldRejectSkippingTwice() throws Exception {

        surveyService.skipSurvey(
                meeting.getId(), firstToken
        );

        mockMvc.perform(
                        post(surveyUrl + "/skip")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(firstToken)
                                )
                )
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code")
                        .value("INVALID_STATE"));
    }

    // 21. Pominiecie wypelnionej ankiety
    @Test
    void shouldRejectSkippingSubmittedSurvey()
            throws Exception {

        surveyService.submitSurvey(
                meeting.getId(), firstToken, 90, null
        );

        mockMvc.perform(
                        post(surveyUrl + "/skip")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(firstToken)
                                )
                )
                .andExpect(status().isConflict());

        assertEquals(90, getSavedSurvey(1001).getScore());
    }

    // 22. Pominiecie ankiety przez zablokowanego uczestnika
    @Test
    void shouldRejectSkippingByBlockedParticipant()
            throws Exception {

        mockMvc.perform(
                        post(surveyUrl + "/skip")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(blockedToken)
                                )
                )
                .andExpect(status().isForbidden());
    }

    // 23. Pominiecie ankiety bez tokenu
    @Test
    void shouldRejectSkippingWithoutToken()
            throws Exception {

        mockMvc.perform(
                        post(surveyUrl + "/skip")
                )
                .andExpect(status().isForbidden());
    }

    // 24. Niezaleznosc ankiet dwoch uczestnikow
    @Test
    void shouldIsolateParticipantsThroughApi()
            throws Exception {

        mockMvc.perform(
                        post(surveyUrl + "/skip")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(firstToken)
                                )
                )
                .andExpect(status().isOk());

        mockMvc.perform(
                        get(surveyUrl)
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(secondToken)
                                )
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status")
                        .value("PENDING"));

        assertEquals(
                SurveyStatus.SKIPPED,
                getSavedSurvey(1001).getStatus()
        );

        assertEquals(
                SurveyStatus.PENDING,
                getSavedSurvey(1002).getStatus()
        );
    }
    // 25. Proba podania cudzego numeru uczestnika
    @Test
    void shouldRejectInjectedAnonymousId() throws Exception {

        String json = """
                {
                    "score": 100,
                    "anonymousId": 1002
                }
                """;

        mockMvc.perform(
                        post(surveyUrl + "/submit")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(firstToken)
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code")
                        .value("INVALID_REQUEST"));

        assertEquals(
                SurveyStatus.PENDING,
                getSavedSurvey(1001).getStatus()
        );

        assertEquals(
                SurveyStatus.PENDING,
                getSavedSurvey(1002).getStatus()
        );
    }

    // 26. Proba wymuszenia statusu ankiety
    @Test
    void shouldRejectInjectedSurveyStatus() throws Exception {

        String json = """
                {
                    "score": 80,
                    "status": "SKIPPED"
                }
                """;

        mockMvc.perform(
                        post(surveyUrl + "/submit")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(firstToken)
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isBadRequest());

        assertEquals(
                SurveyStatus.PENDING,
                getSavedSurvey(1001).getStatus()
        );
    }

    // 27. Proba podania identyfikatora prowadzacego
    @Test
    void shouldRejectInjectedHostId() throws Exception {

        String json = """
                {
                    "score": 90,
                    "hostId": "%s"
                }
                """.formatted(hostId);

        mockMvc.perform(
                        post(surveyUrl + "/submit")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(firstToken)
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isBadRequest());

        assertNull(getSavedSurvey(1001).getScore());
    }

    // 28. Proba podania identyfikatora innego spotkania
    @Test
    void shouldRejectInjectedMeetingId() throws Exception {

        String json = """
                {
                    "score": 75,
                    "meetingId": "%s"
                }
                """.formatted(UUID.randomUUID());

        mockMvc.perform(
                        post(surveyUrl + "/submit")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(firstToken)
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isBadRequest());

        assertNull(getSavedSurvey(1001).getScore());
    }

    // 29. Proba przeslania tokenu w JSON
    @Test
    void shouldRejectInjectedToken() throws Exception {

        String json = """
                {
                    "score": 90,
                    "token": "%s"
                }
                """.formatted(secondToken);

        mockMvc.perform(
                        post(surveyUrl + "/submit")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(firstToken)
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isBadRequest());

        assertNull(getSavedSurvey(1001).getScore());
        assertNull(getSavedSurvey(1002).getScore());
    }

    // 30. Proba przeslania adresu email
    @Test
    void shouldRejectInjectedEmail() throws Exception {

        String json = """
                {
                    "score": 95,
                    "email": "student@student.agh.edu.pl"
                }
                """;

        mockMvc.perform(
                        post(surveyUrl + "/submit")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(firstToken)
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isBadRequest());

        assertNull(getSavedSurvey(1001).getScore());
    }
    // 31. Brak danych identyfikujacych w odpowiedzi
    @Test
    void shouldNotExposeSensitiveSurveyFields()
            throws Exception {

        mockMvc.perform(
                        get(surveyUrl)
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(firstToken)
                                )
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.anonymousId")
                        .doesNotHaveJsonPath())
                .andExpect(jsonPath("$.email")
                        .doesNotHaveJsonPath())
                .andExpect(jsonPath("$.token")
                        .doesNotHaveJsonPath())
                .andExpect(jsonPath("$.tokenHash")
                        .doesNotHaveJsonPath())
                .andExpect(jsonPath("$.hostId")
                        .doesNotHaveJsonPath())
                .andExpect(jsonPath("$.blocked")
                        .doesNotHaveJsonPath())
                .andExpect(jsonPath("$.blockReason")
                        .doesNotHaveJsonPath());
    }

    // 32. Brak tokenu i jego skrotu w calej odpowiedzi
    @Test
    void shouldNotExposeTokenInResponse() throws Exception {

        String response = mockMvc.perform(
                        get(surveyUrl)
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(firstToken)
                                )
                )
                .andExpect(status().isOk())
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertFalse(response.contains(firstToken));

        assertFalse(response.contains(
                tokenService.hashToken(firstToken)
        ));

        assertFalse(response.contains(hostId.toString()));
    }

    // 33. Brak danych poufnych po oddaniu glosu
    @Test
    void shouldNotExposeSensitiveFieldsAfterSubmission()
            throws Exception {

        String json = """
                {
                    "score": 90,
                    "comment": "Komentarz"
                }
                """;

        mockMvc.perform(
                        post(surveyUrl + "/submit")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(firstToken)
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.anonymousId")
                        .doesNotHaveJsonPath())
                .andExpect(jsonPath("$.tokenHash")
                        .doesNotHaveJsonPath())
                .andExpect(jsonPath("$.hostId")
                        .doesNotHaveJsonPath())
                .andExpect(jsonPath("$.email")
                        .doesNotHaveJsonPath());
    }

    // 34. Brak informacji o przyczynie blokady
    @Test
    void shouldNotExposeBlockReason() throws Exception {

        String response = mockMvc.perform(
                        get(surveyUrl)
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(blockedToken)
                                )
                )
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.blockReason")
                        .doesNotHaveJsonPath())
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertFalse(response.contains("SPAM"));
        assertFalse(response.contains("MANUAL"));
        assertFalse(response.contains(blockedToken));
    }

    // 35. Brak szczegolow technicznych w odpowiedzi bledu
    @Test
    void shouldNotExposeInternalErrorDetails()
            throws Exception {

        mockMvc.perform(
                        get(surveyUrl)
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer("invalid-token")
                                )
                )
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.exception")
                        .doesNotHaveJsonPath())
                .andExpect(jsonPath("$.trace")
                        .doesNotHaveJsonPath())
                .andExpect(jsonPath("$.stackTrace")
                        .doesNotHaveJsonPath())
                .andExpect(jsonPath("$.sql")
                        .doesNotHaveJsonPath())
                .andExpect(jsonPath("$.cause")
                        .doesNotHaveJsonPath());
    }
    // 36. Token przekazany jako parametr URL
    @Test
    void shouldRejectTokenInUrl() throws Exception {

        mockMvc.perform(
                        get(surveyUrl)
                                .param("token", firstToken)
                )
                .andExpect(status().isForbidden());
    }

    // 37. Token uczestnika z innego spotkania
    @Test
    void shouldRejectTokenFromAnotherMeeting()
            throws Exception {

        Meeting anotherMeeting = createMeeting();

        addParticipant(
                anotherMeeting.getId(),
                1001,
                null
        );

        meetingService.endChat(
                anotherMeeting.getId(), hostId
        );

        String anotherUrl = "/api/meetings/"
                + anotherMeeting.getId()
                + "/survey";

        mockMvc.perform(
                        get(anotherUrl)
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(firstToken)
                                )
                )
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code")
                        .value("ACCESS_DENIED"));
    }

    // 38. Proba glosowania w innym spotkaniu
    @Test
    void shouldRejectVotingInAnotherMeeting()
            throws Exception {

        Meeting anotherMeeting = createMeeting();

        addParticipant(
                anotherMeeting.getId(),
                1001,
                null
        );

        meetingService.endChat(
                anotherMeeting.getId(), hostId
        );

        String anotherUrl = "/api/meetings/"
                + anotherMeeting.getId()
                + "/survey/submit";

        String json = """
                {
                    "score": 100
                }
                """;

        mockMvc.perform(
                        post(anotherUrl)
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(firstToken)
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isForbidden());

        Survey unchanged = surveyRepository
                .findByMeetingIdAndAnonymousId(
                        anotherMeeting.getId(), 1001
                )
                .orElseThrow();

        assertEquals(
                SurveyStatus.PENDING,
                unchanged.getStatus()
        );

        assertNull(unchanged.getScore());
    }

    // 39. Glosowanie przez zablokowanego uczestnika
    @Test
    void shouldRejectSubmissionByBlockedParticipant()
            throws Exception {

        String json = """
                {
                    "score": 100
                }
                """;

        mockMvc.perform(
                        post(surveyUrl + "/submit")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(blockedToken)
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isForbidden());

        assertTrue(
                surveyRepository
                        .findByMeetingIdAndAnonymousId(
                                meeting.getId(), 1003
                        )
                        .isEmpty()
        );
    }

    // 40. Odczyt po zakonczeniu spotkania
    @Test
    void shouldRejectReadingAfterMeetingFinished()
            throws Exception {

        surveyService.finishMeeting(
                meeting.getId(), hostId
        );

        mockMvc.perform(
                        get(surveyUrl)
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(firstToken)
                                )
                )
                .andExpect(status().isForbidden());
    }

    // 41. Glosowanie po zakonczeniu spotkania
    @Test
    void shouldRejectVotingAfterMeetingFinished()
            throws Exception {

        surveyService.finishMeeting(
                meeting.getId(), hostId
        );

        String json = """
                {
                    "score": 90
                }
                """;

        mockMvc.perform(
                        post(surveyUrl + "/submit")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(firstToken)
                                )
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(json)
                )
                .andExpect(status().isForbidden());

        assertEquals(
                SurveyStatus.PENDING,
                getSavedSurvey(1001).getStatus()
        );
    }

    // 42. Pominiecie ankiety po zakonczeniu spotkania
    @Test
    void shouldRejectSkippingAfterMeetingFinished()
            throws Exception {

        surveyService.finishMeeting(
                meeting.getId(), hostId
        );

        mockMvc.perform(
                        post(surveyUrl + "/skip")
                                .header(
                                        HttpHeaders.AUTHORIZATION,
                                        bearer(firstToken)
                                )
                )
                .andExpect(status().isForbidden());

        assertEquals(
                SurveyStatus.PENDING,
                getSavedSurvey(1001).getStatus()
        );
    }
}