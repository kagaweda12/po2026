package agh.chatanonim.web.controller;

import agh.chatanonim.model.AnonymousParticipant;
import agh.chatanonim.model.HostAccount;
import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;
import agh.chatanonim.model.Message;

import agh.chatanonim.repository.AnonymousParticipantRepository;
import agh.chatanonim.repository.MeetingRepository;
import agh.chatanonim.repository.MessageRepository;

import agh.chatanonim.security.HostPrincipal;

import agh.chatanonim.service.ChatService;
import agh.chatanonim.service.TokenService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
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
class HostChatControllerTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private MeetingRepository meetingRepository;

    @Autowired
    private MessageRepository messageRepository;

    @Autowired
    private AnonymousParticipantRepository participantRepository;

    @Autowired
    private ChatService chatService;

    @Autowired
    private TokenService tokenService;

    private MockMvc mockMvc;

    private HostPrincipal host;
    private Meeting meeting;

    private static final String URL =
            "/api/host/meetings/{meetingId}/messages";

    private static final int ANONYMOUS_ID = 1001;

    @BeforeEach
    void setUp() {

        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        host = createHost("first_host");

        meeting = createMeeting(host.getHostId());
    }

    // Przygotowanie prowadzacego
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

    // Przygotowanie aktywnego czatu
    private Meeting createMeeting(UUID hostId) {

        Meeting newMeeting = new Meeting(
                UUID.randomUUID(),
                "Test czatu prowadzacego",
                hostId,
                MeetingStatus.CHAT
        );

        meetingRepository.save(newMeeting);

        return newMeeting;
    }

    // Przygotowanie anonimowego pytania
    private Message createQuestion(UUID meetingId) {

        String token = tokenService.generateToken();

        participantRepository.save(
                new AnonymousParticipant(
                        meetingId,
                        ANONYMOUS_ID,
                        tokenService.hashToken(token)
                )
        );

        return chatService.sendQuestion(
                meetingId,
                token,
                "Pytanie uczestnika"
        );
    }

    // Przygotowanie tresci wiadomosci
    private String messageJson(String text) {

        return """
                {
                    "text": "%s"
                }
                """.formatted(text);
    }

    // 1. Wyslanie wiadomosci i odczyt historii
    @Test
    void shouldSendHostMessageAndReadHistory()
            throws Exception {

        mockMvc.perform(
                        post(URL, meeting.getId())
                                .with(user(host))
                                .with(csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(messageJson("Witam wszystkich"))
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.text")
                        .value("Witam wszystkich"))
                .andExpect(jsonPath("$.type")
                        .value("HOST_MESSAGE"))
                .andExpect(jsonPath("$.authorId").doesNotExist())
                .andExpect(jsonPath("$.replyToId").doesNotExist())
                .andExpect(jsonPath("$.hostId").doesNotHaveJsonPath());

        // Odczyt historii czatu
        mockMvc.perform(
                        get(URL, meeting.getId())
                                .with(user(host))
                )
                .andExpect(status().isOk())
                .andExpect(header().string(
                        "Cache-Control", "no-store"
                ))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].type")
                        .value("HOST_MESSAGE"))
                .andExpect(jsonPath("$[0].text")
                        .value("Witam wszystkich"));
    }

    // 2. Odpowiedz na anonimowe pytanie
    @Test
    void shouldReplyToAnonymousQuestion()
            throws Exception {

        Message question = createQuestion(meeting.getId());

        mockMvc.perform(
                        post(URL + "/{questionId}/reply",
                                meeting.getId(),
                                question.getId())
                                .with(user(host))
                                .with(csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(messageJson("Odpowiedz prowadzacego"))
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type")
                        .value("HOST_REPLY"))
                .andExpect(jsonPath("$.replyToId")
                        .value(question.getId().toString()))
                .andExpect(jsonPath("$.authorId").doesNotExist())
                .andExpect(jsonPath("$.email").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.token").doesNotHaveJsonPath());

        // Sprawdzenie chronologii i anonimowosci
        mockMvc.perform(
                        get(URL, meeting.getId())
                                .with(user(host))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].type").value("QUESTION"))
                .andExpect(jsonPath("$[0].authorId")
                        .value(ANONYMOUS_ID))
                .andExpect(jsonPath("$[0].email")
                        .doesNotHaveJsonPath())
                .andExpect(jsonPath("$[0].tokenHash")
                        .doesNotHaveJsonPath())
                .andExpect(jsonPath("$[1].type").value("HOST_REPLY"))
                .andExpect(jsonPath("$[1].replyToId")
                        .value(question.getId().toString()));
    }

    // 3. Ochrona przed obcym prowadzacym
    @Test
    void shouldRejectAnotherHost()
            throws Exception {

        HostPrincipal otherHost = createHost("second_host");

        Message question = createQuestion(meeting.getId());

        // Proba odczytu historii
        mockMvc.perform(
                        get(URL, meeting.getId())
                                .with(user(otherHost))
                )
                .andExpect(status().isForbidden());

        // Proba wyslania wiadomosci
        mockMvc.perform(
                        post(URL, meeting.getId())
                                .with(user(otherHost))
                                .with(csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(messageJson("Test"))
                )
                .andExpect(status().isForbidden());

        // Proba odpowiedzi na pytanie
        mockMvc.perform(
                        post(URL + "/{questionId}/reply",
                                meeting.getId(),
                                question.getId())
                                .with(user(otherHost))
                                .with(csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(messageJson("Test"))
                )
                .andExpect(status().isForbidden());

        // W bazie pozostalo tylko pytanie uczestnika
        assertEquals(
                1,
                messageRepository
                        .findByMeetingIdOrderByCreatedAtAsc(
                                meeting.getId()
                        ).size()
        );

        // Obcy prowadzacy nie poznaje statusu czatu
        meetingRepository.updateStatus(
                meeting.getId(),
                MeetingStatus.SURVEY
        );

        mockMvc.perform(
                        get(URL, meeting.getId())
                                .with(user(otherHost))
                )
                .andExpect(status().isForbidden());
    }

    // 4. Ochrona przed nieprawidlowymi odpowiedziami
    @Test
    void shouldRejectInvalidReplyTargets()
            throws Exception {

        Meeting secondMeeting = createMeeting(
                host.getHostId()
        );

        Message otherQuestion = createQuestion(
                secondMeeting.getId()
        );

        // Odpowiedz na pytanie z innego spotkania
        mockMvc.perform(
                        post(URL + "/{questionId}/reply",
                                meeting.getId(),
                                otherQuestion.getId())
                                .with(user(host))
                                .with(csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(messageJson("Test"))
                )
                .andExpect(status().isBadRequest());

        Message hostMessage = chatService.sendHostMessage(
                meeting.getId(),
                host.getHostId(),
                "Wiadomosc prowadzacego"
        );

        // Odpowiedz na wiadomosc prowadzacego
        mockMvc.perform(
                        post(URL + "/{questionId}/reply",
                                meeting.getId(),
                                hostMessage.getId())
                                .with(user(host))
                                .with(csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(messageJson("Test"))
                )
                .andExpect(status().isBadRequest());

        // Nie zapisano nieprawidlowych odpowiedzi
        assertEquals(
                1,
                messageRepository
                        .findByMeetingIdOrderByCreatedAtAsc(
                                meeting.getId()
                        ).size()
        );

        assertEquals(
                1,
                messageRepository
                        .findByMeetingIdOrderByCreatedAtAsc(
                                secondMeeting.getId()
                        ).size()
        );
    }
}