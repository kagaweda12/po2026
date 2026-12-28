package agh.chatanonim.web.controller;

import agh.chatanonim.model.AnonymousParticipant;
import agh.chatanonim.model.BlockReason;
import agh.chatanonim.model.HostAccount;
import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;

import agh.chatanonim.repository.AnonymousParticipantRepository;
import agh.chatanonim.repository.MeetingRepository;

import agh.chatanonim.security.HostPrincipal;
import agh.chatanonim.service.TokenService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class HostParticipantControllerTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private MeetingRepository meetingRepository;

    @Autowired
    private AnonymousParticipantRepository participantRepository;

    @Autowired
    private TokenService tokenService;

    private MockMvc mockMvc;

    private HostPrincipal host;
    private Meeting meeting;
    private String token;

    private static final int ANONYMOUS_ID = 1001;

    private static final String BLOCK_URL =
            "/api/host/meetings/{meetingId}/participants/{anonymousId}/block";

    private static final String CHAT_URL =
            "/api/meetings/{meetingId}/messages";

    @BeforeEach
    void setUp() {

        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        // Przygotowanie prowadzacego
        host = createHost("first_host");

        // Przygotowanie aktywnego czatu
        meeting = createMeeting(host.getHostId());

        // Przygotowanie anonimowego uczestnika
        token = addParticipant(meeting.getId());
    }

    // Utworzenie testowego prowadzacego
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

    // Utworzenie spotkania w fazie czatu
    private Meeting createMeeting(UUID hostId) {

        Meeting newMeeting = new Meeting(
                UUID.randomUUID(),
                "Test blokowania uczestnikow",
                hostId,
                MeetingStatus.CHAT
        );

        meetingRepository.save(newMeeting);

        return newMeeting;
    }

    // Dodanie anonimowego uczestnika
    private String addParticipant(UUID meetingId) {

        String participantToken = tokenService.generateToken();

        participantRepository.save(
                new AnonymousParticipant(
                        meetingId,
                        ANONYMOUS_ID,
                        tokenService.hashToken(participantToken)
                )
        );

        return participantToken;
    }

    // Pobranie aktualnego stanu uczestnika
    private AnonymousParticipant getParticipant(UUID meetingId) {

        return participantRepository
                .findByMeetingIdAndAnonymousId(
                        meetingId,
                        ANONYMOUS_ID
                )
                .orElseThrow();
    }

    // 1. Reczna blokada i utrata dostepu do czatu
    @Test
    void shouldBlockParticipantAndPreventChatAccess()
            throws Exception {

        // Uczestnik poczatkowo nie jest zablokowany
        assertFalse(getParticipant(meeting.getId()).isBlocked());

        // Potwierdzenie dostepu przed blokada
        mockMvc.perform(
                        get(CHAT_URL, meeting.getId())
                                .header(HttpHeaders.AUTHORIZATION,
                                        "Bearer " + token)
                )
                .andExpect(status().isOk());

        // Reczna blokada przez prowadzacego
        mockMvc.perform(
                        post(BLOCK_URL,
                                meeting.getId(), ANONYMOUS_ID)
                                .with(user(host))
                                .with(csrf())
                )
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        // Sprawdzenie blokady w PostgreSQL
        AnonymousParticipant participant =
                getParticipant(meeting.getId());

        assertTrue(participant.isBlocked());

        assertEquals(
                BlockReason.MANUAL,
                participant.getBlockReason()
        );

        // Brak dostepu do historii czatu
        mockMvc.perform(
                        get(CHAT_URL, meeting.getId())
                                .header(HttpHeaders.AUTHORIZATION,
                                        "Bearer " + token)
                )
                .andExpect(status().isForbidden());

        // Brak mozliwosci wysylania wiadomosci
        mockMvc.perform(
                        post(CHAT_URL, meeting.getId())
                                .header(HttpHeaders.AUTHORIZATION,
                                        "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "text": "Test po blokadzie"
                                        }
                                        """)
                )
                .andExpect(status().isForbidden());
    }

    // 2. Ochrona przed obcym prowadzacym i izolacja spotkan
    @Test
    void shouldIsolateParticipantBlocksBetweenMeetings()
            throws Exception {

        HostPrincipal otherHost = createHost("second_host");

        Meeting secondMeeting = createMeeting(
                otherHost.getHostId()
        );

        // Ten sam anonimowy numer w drugim spotkaniu
        addParticipant(secondMeeting.getId());

        // Proba blokady przez obcego prowadzacego
        mockMvc.perform(
                        post(BLOCK_URL,
                                meeting.getId(), ANONYMOUS_ID)
                                .with(user(otherHost))
                                .with(csrf())
                )
                .andExpect(status().isForbidden());

        // Obaj uczestnicy nadal aktywni
        assertFalse(getParticipant(meeting.getId()).isBlocked());

        assertFalse(
                getParticipant(secondMeeting.getId()).isBlocked()
        );

        // Poprawna blokada we wlasnym spotkaniu
        mockMvc.perform(
                        post(BLOCK_URL,
                                secondMeeting.getId(), ANONYMOUS_ID)
                                .with(user(otherHost))
                                .with(csrf())
                )
                .andExpect(status().isNoContent());

        // Blokada dotyczy tylko drugiego spotkania
        assertFalse(getParticipant(meeting.getId()).isBlocked());

        assertTrue(
                getParticipant(secondMeeting.getId()).isBlocked()
        );

        assertEquals(
                BlockReason.MANUAL,
                getParticipant(secondMeeting.getId()).getBlockReason()
        );
    }

    // 3. Blokada niedostepna po zakonczeniu czatu
    @Test
    void shouldRejectBlockingOutsideChat()
            throws Exception {

        // Przejscie do fazy ankiet
        meetingRepository.updateStatus(
                meeting.getId(),
                MeetingStatus.SURVEY
        );

        // Proba blokady podczas ankiety
        mockMvc.perform(
                        post(BLOCK_URL,
                                meeting.getId(), ANONYMOUS_ID)
                                .with(user(host))
                                .with(csrf())
                )
                .andExpect(status().isConflict());

        // Brak zmiany stanu uczestnika
        AnonymousParticipant participant =
                getParticipant(meeting.getId());

        assertFalse(participant.isBlocked());
        assertNull(participant.getBlockReason());
    }
}