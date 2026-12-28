package agh.chatanonim.web.controller;

import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;
import agh.chatanonim.model.Registration;
import agh.chatanonim.model.RegistrationStatus;

import agh.chatanonim.repository.MeetingRepository;
import agh.chatanonim.repository.RegistrationRepository;

import agh.chatanonim.service.MeetingService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.context.WebApplicationContext;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
class RegistrationControllerTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private MeetingService meetingService;

    @Autowired
    private MeetingRepository meetingRepository;

    @Autowired
    private RegistrationRepository registrationRepository;

    private MockMvc mockMvc;

    private Meeting meeting;

    private static final String URL =
            "/api/meetings/{meetingId}/registrations";

    private static final String EMAIL =
            "student123@student.agh.edu.pl";

    @BeforeEach
    void setUp() {

        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        // Utworzenie spotkania z otwarta rejestracja
        meeting = meetingService.createMeeting(
                "Test rejestracji API",
                UUID.randomUUID()
        );
    }

    // Przygotowanie danych rejestracji
    private String registrationJson(String email) {

        return """
                {
                    "email": "%s"
                }
                """.formatted(email);
    }

    // 1. Publiczna rejestracja bez logowania
    @Test
    void shouldRegisterParticipantWithoutAuthentication()
            throws Exception {

        mockMvc.perform(
                        post(URL, meeting.getId())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(registrationJson(EMAIL))
                )
                .andExpect(status().isAccepted())
                .andExpect(content().string(""))
                .andExpect(header().string(
                        "Cache-Control", "no-store"
                ));

        // Sprawdzenie zapisu w PostgreSQL
        List<Registration> registrations =
                registrationRepository.findByMeetingId(
                        meeting.getId()
                );

        assertEquals(1, registrations.size());

        Registration registration = registrations.get(0);

        assertEquals(EMAIL, registration.getEmail());

        assertEquals(
                meeting.getId(),
                registration.getMeetingId()
        );

        assertEquals(
                RegistrationStatus.PENDING,
                registration.getStatus()
        );
    }

    // 2. Ochrona informacji o ponownej rejestracji
    @Test
    void shouldHideDuplicateRegistration()
            throws Exception {

        MvcResult first = mockMvc.perform(
                        post(URL, meeting.getId())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(registrationJson(EMAIL))
                )
                .andExpect(status().isAccepted())
                .andExpect(content().string(""))
                .andReturn();

        MvcResult second = mockMvc.perform(
                        post(URL, meeting.getId())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(registrationJson(EMAIL))
                )
                .andExpect(status().isAccepted())
                .andExpect(content().string(""))
                .andReturn();

        // Identyczny kod odpowiedzi
        assertEquals(
                first.getResponse().getStatus(),
                second.getResponse().getStatus()
        );

        // Identyczna tresc odpowiedzi
        assertEquals(
                first.getResponse().getContentAsString(),
                second.getResponse().getContentAsString()
        );

        // Brak podwojnego zapisu
        assertEquals(
                1,
                registrationRepository
                        .findByMeetingId(meeting.getId())
                        .size()
        );
    }

    // 3. Odrzucenie adresu spoza domeny AGH
    @Test
    void shouldRejectEmailOutsideAghDomain()
            throws Exception {

        String invalidEmail = "student@example.com";

        MvcResult result = mockMvc.perform(
                        post(URL, meeting.getId())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(registrationJson(invalidEmail))
                )
                .andExpect(status().isBadRequest())
                .andReturn();

        // Brak adresu email w odpowiedzi bledu
        assertFalse(
                result.getResponse()
                        .getContentAsString()
                        .contains(invalidEmail)
        );

        // Brak zapisu w bazie
        assertTrue(
                registrationRepository
                        .findByMeetingId(meeting.getId())
                        .isEmpty()
        );
    }

    // 4. Blokada rejestracji po rozpoczeciu czatu
    @Test
    void shouldRejectRegistrationAfterChatStarted()
            throws Exception {

        // Symulacja rozpoczetego czatu
        meetingRepository.updateStatus(
                meeting.getId(),
                MeetingStatus.CHAT
        );

        mockMvc.perform(
                        post(URL, meeting.getId())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(registrationJson(EMAIL))
                )
                .andExpect(status().isConflict());

        assertTrue(
                registrationRepository
                        .findByMeetingId(meeting.getId())
                        .isEmpty()
        );
    }

    // 5. Ochrona przed samodzielna akceptacja zgloszenia
    @Test
    void shouldRejectInjectedRegistrationStatus()
            throws Exception {

        String request = """
                {
                    "email": "student123@student.agh.edu.pl",
                    "status": "ACCEPTED"
                }
                """;

        mockMvc.perform(
                        post(URL, meeting.getId())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(request)
                )
                .andExpect(status().isBadRequest());

        // Niepoprawne zgloszenie nie zostalo zapisane
        assertTrue(
                registrationRepository
                        .findByMeetingId(meeting.getId())
                        .isEmpty()
        );
    }
}