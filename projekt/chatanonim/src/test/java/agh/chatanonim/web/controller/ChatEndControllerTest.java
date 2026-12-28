package agh.chatanonim.web.controller;

import agh.chatanonim.model.AnonymousParticipant;
import agh.chatanonim.model.BlockReason;
import agh.chatanonim.model.HostAccount;
import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;
import agh.chatanonim.model.Survey;
import agh.chatanonim.model.SurveyStatus;

import agh.chatanonim.repository.AnonymousParticipantRepository;
import agh.chatanonim.repository.MeetingRepository;
import agh.chatanonim.repository.SurveyRepository;

import agh.chatanonim.security.HostPrincipal;

import agh.chatanonim.service.TokenService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ChatEndControllerTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private MeetingRepository meetingRepository;

    @Autowired
    private AnonymousParticipantRepository participantRepository;

    @Autowired
    private SurveyRepository surveyRepository;

    @Autowired
    private TokenService tokenService;

    private MockMvc mockMvc;

    private HostPrincipal host;
    private Meeting meeting;

    private static final String URL =
            "/api/host/meetings/{meetingId}/end-chat";

    @BeforeEach
    void setUp() {

        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        // Przygotowanie prowadzacego
        host = createHost("first_host");

        // Przygotowanie aktywnego czatu
        meeting = new Meeting(
                UUID.randomUUID(),
                "Test zakonczenia czatu",
                host.getHostId(),
                MeetingStatus.CHAT
        );

        meetingRepository.save(meeting);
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

    // Dodanie anonimowego uczestnika
    private void addParticipant(int anonymousId) {

        String token = tokenService.generateToken();

        participantRepository.save(
                new AnonymousParticipant(
                        meeting.getId(),
                        anonymousId,
                        tokenService.hashToken(token)
                )
        );
    }

    // Pobranie aktualnego statusu spotkania
    private MeetingStatus getMeetingStatus() {

        return meetingRepository
                .findById(meeting.getId())
                .orElseThrow()
                .getStatus();
    }

    // 1. Zakonczenie czatu i utworzenie ankiet
    @Test
    void shouldEndChatAndCreateSurveysForActiveParticipants()
            throws Exception {

        // Dwoch aktywnych uczestnikow
        addParticipant(1001);
        addParticipant(1002);

        // Uczestnicy przeznaczeni do blokady
        addParticipant(1003);
        addParticipant(1004);

        // Blokada reczna
        participantRepository.blockParticipant(
                meeting.getId(),
                1003,
                BlockReason.MANUAL
        );

        // Blokada za spam
        participantRepository.blockParticipant(
                meeting.getId(),
                1004,
                BlockReason.SPAM
        );

        // Zakonczenie czatu przez REST API
        mockMvc.perform(
                        post(URL, meeting.getId())
                                .with(user(host))
                                .with(csrf())
                )
                .andExpect(status().isNoContent())
                .andExpect(content().string(""))
                .andExpect(header().string(
                        "Cache-Control", "no-store"
                ));

        // Sprawdzenie zmiany statusu spotkania
        assertEquals(
                MeetingStatus.SURVEY,
                getMeetingStatus()
        );

        // Pobranie utworzonych ankiet
        List<Survey> surveys =
                surveyRepository.findByMeetingId(
                        meeting.getId()
                );

        assertEquals(2, surveys.size());

        // Ankiety aktywnych uczestnikow
        for (int id : List.of(1001, 1002)) {

            Survey survey = surveyRepository
                    .findByMeetingIdAndAnonymousId(
                            meeting.getId(), id
                    )
                    .orElseThrow();

            assertEquals(
                    SurveyStatus.PENDING,
                    survey.getStatus()
            );

            assertNull(survey.getScore());
            assertNull(survey.getComment());
        }

        // Brak ankiet dla zablokowanych uczestnikow
        for (int id : List.of(1003, 1004)) {

            assertTrue(
                    surveyRepository
                            .findByMeetingIdAndAnonymousId(
                                    meeting.getId(), id
                            )
                            .isEmpty()
            );
        }
    }

    // 2. Blokada operacji obcego prowadzacego
    @Test
    void shouldRejectEndingChatByAnotherHost()
            throws Exception {

        addParticipant(1001);

        HostPrincipal otherHost = createHost("second_host");

        mockMvc.perform(
                        post(URL, meeting.getId())
                                .with(user(otherHost))
                                .with(csrf())
                )
                .andExpect(status().isForbidden());

        // Czat pozostaje aktywny
        assertEquals(
                MeetingStatus.CHAT,
                getMeetingStatus()
        );

        // Ankiety nie zostaly utworzone
        assertTrue(
                surveyRepository
                        .findByMeetingId(meeting.getId())
                        .isEmpty()
        );
    }

    // 3. Ochrona przed ponownym zakonczeniem czatu
    @Test
    void shouldRejectEndingChatTwice()
            throws Exception {

        addParticipant(1001);
        addParticipant(1002);

        // Pierwsze poprawne zakonczenie czatu
        mockMvc.perform(
                        post(URL, meeting.getId())
                                .with(user(host))
                                .with(csrf())
                )
                .andExpect(status().isNoContent());

        assertEquals(
                2,
                surveyRepository
                        .findByMeetingId(meeting.getId())
                        .size()
        );

        // Ponowna proba zakonczenia czatu
        mockMvc.perform(
                        post(URL, meeting.getId())
                                .with(user(host))
                                .with(csrf())
                )
                .andExpect(status().isConflict());

        // Status spotkania pozostaje bez zmian
        assertEquals(
                MeetingStatus.SURVEY,
                getMeetingStatus()
        );

        // Brak podwojnego utworzenia ankiet
        assertEquals(
                2,
                surveyRepository
                        .findByMeetingId(meeting.getId())
                        .size()
        );
    }
}