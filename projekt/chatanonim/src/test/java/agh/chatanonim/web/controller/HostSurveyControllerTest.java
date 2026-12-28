package agh.chatanonim.web.controller;

import agh.chatanonim.model.AnonymousParticipant;
import agh.chatanonim.model.HostAccount;
import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;

import agh.chatanonim.repository.AnonymousParticipantRepository;
import agh.chatanonim.repository.MeetingRepository;

import agh.chatanonim.security.HostPrincipal;

import agh.chatanonim.service.MeetingService;
import agh.chatanonim.service.SurveyService;
import agh.chatanonim.service.TokenService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.json.JsonCompareMode;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class HostSurveyControllerTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private MeetingRepository meetingRepository;

    @Autowired
    private AnonymousParticipantRepository participantRepository;

    @Autowired
    private MeetingService meetingService;

    @Autowired
    private SurveyService surveyService;

    @Autowired
    private TokenService tokenService;

    private MockMvc mockMvc;

    private HostPrincipal host;
    private Meeting meeting;

    private String firstToken;
    private String secondToken;
    private String thirdToken;

    private static final String PROGRESS_URL =
            "/api/host/meetings/{meetingId}/survey/progress";

    private static final String RESULTS_URL =
            "/api/host/meetings/{meetingId}/survey/results";

    private static final String FINISH_URL =
            "/api/host/meetings/{meetingId}/finish";

    @BeforeEach
    void setUp() {

        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        // Przygotowanie prowadzacego
        host = createHost("first_host");

        // Utworzenie aktywnego spotkania
        meeting = new Meeting(
                UUID.randomUUID(),
                "Test ankiety prowadzacego",
                host.getHostId(),
                MeetingStatus.CHAT
        );

        meetingRepository.save(meeting);

        // Dodanie trzech anonimowych uczestnikow
        firstToken = addParticipant(1001);
        secondToken = addParticipant(1002);
        thirdToken = addParticipant(1003);

        // Zakonczenie czatu i utworzenie ankiet
        meetingService.endChat(
                meeting.getId(),
                host.getHostId()
        );
    }

    // Przygotowanie testowego prowadzacego
    private HostPrincipal createHost(String username) {

        return new HostPrincipal(
                new HostAccount(
                        UUID.randomUUID(),
                        username,
                        "test_hash",
                        true
                )
        );
    }

    // Dodanie uczestnika i zwrocenie jego tokenu
    private String addParticipant(int anonymousId) {

        String token = tokenService.generateToken();

        participantRepository.save(
                new AnonymousParticipant(
                        meeting.getId(),
                        anonymousId,
                        tokenService.hashToken(token)
                )
        );

        return token;
    }

    // Pobranie aktualnego statusu spotkania
    private MeetingStatus getMeetingStatus() {

        return meetingRepository
                .findById(meeting.getId())
                .orElseThrow()
                .getStatus();
    }

    // 1. Postep ankiety bez ujawniania odpowiedzi
    @Test
    void shouldReturnSurveyProgressWithoutAnswers()
            throws Exception {

        surveyService.submitSurvey(
                meeting.getId(),
                firstToken,
                80,
                "Dobry wyklad"
        );

        surveyService.skipSurvey(
                meeting.getId(),
                secondToken
        );

        mockMvc.perform(
                        get(PROGRESS_URL, meeting.getId())
                                .with(user(host))
                )
                .andExpect(status().isOk())
                .andExpect(header().string(
                        HttpHeaders.CACHE_CONTROL,
                        "no-store"
                ))
                .andExpect(content().json("""
                        {
                            "meetingId": "%s",
                            "total": 3,
                            "submitted": 1,
                            "skipped": 1,
                            "pending": 1
                        }
                        """.formatted(meeting.getId()),
                        JsonCompareMode.STRICT
                ));
    }

    // 2. Brak wynikow podczas trwajacego glosowania
    @Test
    void shouldRejectResultsWhileSurveysArePending()
            throws Exception {

        surveyService.submitSurvey(
                meeting.getId(),
                firstToken,
                90,
                "Ciekawy temat"
        );

        mockMvc.perform(
                        get(RESULTS_URL, meeting.getId())
                                .with(user(host))
                )
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.averageScore")
                        .doesNotExist())
                .andExpect(jsonPath("$.comments")
                        .doesNotExist());
    }

    // 3. Zbiorcze wyniki bez danych uczestnikow
    @Test
    void shouldReturnAnonymousSurveyResults()
            throws Exception {

        surveyService.submitSurvey(
                meeting.getId(),
                firstToken,
                80,
                "Dobry wyklad"
        );

        surveyService.submitSurvey(
                meeting.getId(),
                secondToken,
                100,
                null
        );

        surveyService.skipSurvey(
                meeting.getId(),
                thirdToken
        );

        mockMvc.perform(
                        get(RESULTS_URL, meeting.getId())
                                .with(user(host))
                )
                .andExpect(status().isOk())
                .andExpect(header().string(
                        HttpHeaders.CACHE_CONTROL,
                        "no-store"
                ))
                .andExpect(content().json("""
                        {
                            "meetingId": "%s",
                            "submitted": 2,
                            "averageScore": 90.0,
                            "comments": ["Dobry wyklad"]
                        }
                        """.formatted(meeting.getId()),
                        JsonCompareMode.STRICT
                ));
    }

    // 4. Inny prowadzacy nie ma dostepu do spotkania
    @Test
    void shouldRejectAnotherHost()
            throws Exception {

        HostPrincipal otherHost =
                createHost("second_host");

        mockMvc.perform(
                        get(PROGRESS_URL, meeting.getId())
                                .with(user(otherHost))
                )
                .andExpect(status().isForbidden());

        mockMvc.perform(
                        get(RESULTS_URL, meeting.getId())
                                .with(user(otherHost))
                )
                .andExpect(status().isForbidden());

        mockMvc.perform(
                        post(FINISH_URL, meeting.getId())
                                .with(user(otherHost))
                                .with(csrf())
                )
                .andExpect(status().isForbidden());

        // Spotkanie nadal pozostaje aktywne
        assertEquals(
                MeetingStatus.SURVEY,
                getMeetingStatus()
        );
    }

    // 5. Zakonczenie spotkania z ochrona CSRF
    @Test
    void shouldFinishMeetingOnlyWithValidCsrf()
            throws Exception {

        // Proba zakonczenia bez tokenu CSRF
        mockMvc.perform(
                        post(FINISH_URL, meeting.getId())
                                .with(user(host))
                )
                .andExpect(status().isForbidden());

        assertEquals(
                MeetingStatus.SURVEY,
                getMeetingStatus()
        );

        // Poprawne zakonczenie spotkania
        mockMvc.perform(
                        post(FINISH_URL, meeting.getId())
                                .with(user(host))
                                .with(csrf())
                )
                .andExpect(status().isNoContent())
                .andExpect(header().string(
                        HttpHeaders.CACHE_CONTROL,
                        "no-store"
                ))
                .andExpect(content().string(""));

        // Sprawdzenie statusu w bazie danych
        assertEquals(
                MeetingStatus.FINISHED,
                getMeetingStatus()
        );
    }
}