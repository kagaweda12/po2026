package agh.chatanonim.web.controller;

import agh.chatanonim.model.AnonymousParticipant;
import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;

import agh.chatanonim.repository.AnonymousParticipantRepository;
import agh.chatanonim.repository.MeetingRepository;
import agh.chatanonim.repository.MessageRepository;

import agh.chatanonim.service.TokenService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class ChatControllerTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private MeetingRepository meetingRepository;

    @Autowired
    private AnonymousParticipantRepository participantRepository;

    @Autowired
    private MessageRepository messageRepository;

    @Autowired
    private TokenService tokenService;

    private MockMvc mockMvc;

    private Meeting meeting;
    private String token;

    private static final int ANONYMOUS_ID = 1001;

    private static final String URL =
            "/api/meetings/{meetingId}/messages";

    @BeforeEach
    void setUp() {

        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        // Przygotowanie aktywnego czatu
        meeting = createMeeting();

        // Przygotowanie anonimowego uczestnika
        token = addParticipant(
                meeting.getId(),
                ANONYMOUS_ID
        );
    }

    // Utworzenie spotkania w fazie czatu
    private Meeting createMeeting() {

        Meeting newMeeting = new Meeting(
                UUID.randomUUID(),
                "Test czatu API",
                UUID.randomUUID(),
                MeetingStatus.CHAT
        );

        meetingRepository.save(newMeeting);

        return newMeeting;
    }

    // Utworzenie anonimowego uczestnika
    private String addParticipant(
            UUID meetingId,
            int anonymousId) {

        String participantToken = tokenService.generateToken();

        AnonymousParticipant participant =
                new AnonymousParticipant(
                        meetingId,
                        anonymousId,
                        tokenService.hashToken(participantToken)
                );

        participantRepository.save(participant);

        return participantToken;
    }

    // Przygotowanie tresci wiadomosci
    private String messageJson(String text) {

        return """
                {
                    "text": "%s"
                }
                """.formatted(text);
    }

    // 1. Wyslanie pytania i pobranie historii czatu
    @Test
    void shouldSendQuestionAndReadAnonymousHistory()
            throws Exception {

        MvcResult result = mockMvc.perform(
                        post(URL, meeting.getId())
                                .header(HttpHeaders.AUTHORIZATION,
                                        "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(messageJson("Pytanie testowe"))
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.meetingId")
                        .value(meeting.getId().toString()))
                .andExpect(jsonPath("$.authorId")
                        .value(ANONYMOUS_ID))
                .andExpect(jsonPath("$.text")
                        .value("Pytanie testowe"))
                .andExpect(jsonPath("$.type").value("QUESTION"))
                .andExpect(jsonPath("$.email").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.token").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.tokenHash").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.hostId").doesNotHaveJsonPath())
                .andReturn();

        String response =
                result.getResponse().getContentAsString();

        // Ochrona tokenu i jego hasha
        assertFalse(response.contains(token));
        assertFalse(response.contains(tokenService.hashToken(token)));

        // Pobranie historii czatu
        mockMvc.perform(
                        get(URL, meeting.getId())
                                .header(HttpHeaders.AUTHORIZATION,
                                        "Bearer " + token)
                )
                .andExpect(status().isOk())
                .andExpect(header().string(
                        "Cache-Control", "no-store"
                ))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].authorId")
                        .value(ANONYMOUS_ID))
                .andExpect(jsonPath("$[0].text")
                        .value("Pytanie testowe"))
                .andExpect(jsonPath("$[0].type")
                        .value("QUESTION"))
                .andExpect(jsonPath("$[0].email")
                        .doesNotHaveJsonPath())
                .andExpect(jsonPath("$[0].token")
                        .doesNotHaveJsonPath());
    }

    // 2. Brak tokenu i nieprawidlowy token
    @Test
    void shouldRejectMissingOrInvalidToken()
            throws Exception {

        // Brak tokenu przy odczycie
        mockMvc.perform(
                        get(URL, meeting.getId())
                )
                .andExpect(status().isForbidden());

        // Brak tokenu przy wysylaniu
        mockMvc.perform(
                        post(URL, meeting.getId())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(messageJson("Test"))
                )
                .andExpect(status().isForbidden());

        // Nieprawidlowy format tokenu
        mockMvc.perform(
                        get(URL, meeting.getId())
                                .header(HttpHeaders.AUTHORIZATION,
                                        "Bearer invalid_token")
                )
                .andExpect(status().isForbidden());

        // Poprawny format, ale nieistniejacy uczestnik
        mockMvc.perform(
                        post(URL, meeting.getId())
                                .header(HttpHeaders.AUTHORIZATION,
                                        "Bearer " + tokenService.generateToken())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(messageJson("Test"))
                )
                .andExpect(status().isForbidden());

        // Brak nieautoryzowanych wiadomosci
        assertTrue(
                messageRepository
                        .findByMeetingIdOrderByCreatedAtAsc(
                                meeting.getId()
                        ).isEmpty()
        );
    }

    // 3. Izolacja tokenow pomiedzy spotkaniami
    @Test
    void shouldRejectTokenFromAnotherMeeting()
            throws Exception {

        Meeting secondMeeting = createMeeting();

        // Ten sam numer anonimowy w innym spotkaniu
        addParticipant(secondMeeting.getId(), ANONYMOUS_ID);

        // Proba odczytu historii innego spotkania
        mockMvc.perform(
                        get(URL, secondMeeting.getId())
                                .header(HttpHeaders.AUTHORIZATION,
                                        "Bearer " + token)
                )
                .andExpect(status().isForbidden());

        // Proba wyslania wiadomosci do innego spotkania
        mockMvc.perform(
                        post(URL, secondMeeting.getId())
                                .header(HttpHeaders.AUTHORIZATION,
                                        "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(messageJson("Test"))
                )
                .andExpect(status().isForbidden());

        assertTrue(
                messageRepository
                        .findByMeetingIdOrderByCreatedAtAsc(
                                secondMeeting.getId()
                        ).isEmpty()
        );
    }

    // 4. Ochrona przed podszywaniem sie pod autora
    @Test
    void shouldRejectInjectedAuthorAndMessageType()
            throws Exception {

        String fakeAuthor = """
                {
                    "text": "Test",
                    "authorId": 9999
                }
                """;

        String fakeHost = """
                {
                    "text": "Test",
                    "type": "HOST_MESSAGE"
                }
                """;

        // Proba podmiany anonimowego autora
        mockMvc.perform(
                        post(URL, meeting.getId())
                                .header(HttpHeaders.AUTHORIZATION,
                                        "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(fakeAuthor)
                )
                .andExpect(status().isBadRequest());

        // Proba wyslania wiadomosci jako prowadzacy
        mockMvc.perform(
                        post(URL, meeting.getId())
                                .header(HttpHeaders.AUTHORIZATION,
                                        "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(fakeHost)
                )
                .andExpect(status().isBadRequest());

        // Zadna wiadomosc nie zostala zapisana
        assertTrue(
                messageRepository
                        .findByMeetingIdOrderByCreatedAtAsc(
                                meeting.getId()
                        ).isEmpty()
        );
    }

    // 5. Mechanizm antyspamowy przez REST API
    @Test
    void shouldBlockParticipantAfterSpam()
            throws Exception {

        // Trzy dozwolone wiadomosci
        for (int i = 1; i <= 3; i++) {

            mockMvc.perform(
                            post(URL, meeting.getId())
                                    .header(HttpHeaders.AUTHORIZATION,
                                            "Bearer " + token)
                                    .contentType(MediaType.APPLICATION_JSON)
                                    .content(messageJson("Pytanie " + i))
                    )
                    .andExpect(status().isCreated());
        }

        // Czwarta wiadomosc przekracza limit
        mockMvc.perform(
                        post(URL, meeting.getId())
                                .header(HttpHeaders.AUTHORIZATION,
                                        "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(messageJson("Spam"))
                )
                .andExpect(status().isTooManyRequests());

        // Sprawdzenie blokady w PostgreSQL
        AnonymousParticipant participant =
                participantRepository
                        .findByMeetingIdAndAnonymousId(
                                meeting.getId(),
                                ANONYMOUS_ID
                        )
                        .orElseThrow();

        assertTrue(participant.isBlocked());

        // Zablokowany uczestnik nie moze czytac historii
        mockMvc.perform(
                        get(URL, meeting.getId())
                                .header(HttpHeaders.AUTHORIZATION,
                                        "Bearer " + token)
                )
                .andExpect(status().isForbidden());

        // Zablokowany uczestnik nie moze dalej pisac
        mockMvc.perform(
                        post(URL, meeting.getId())
                                .header(HttpHeaders.AUTHORIZATION,
                                        "Bearer " + token)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(messageJson("Kolejna proba"))
                )
                .andExpect(status().isForbidden());

        // W bazie pozostaly trzy dozwolone wiadomosci
        assertEquals(
                3,
                messageRepository
                        .findByMeetingIdOrderByCreatedAtAsc(
                                meeting.getId()
                        ).size()
        );
    }
}