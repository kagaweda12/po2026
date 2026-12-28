package agh.chatanonim.web.controller;

import agh.chatanonim.model.HostAccount;
import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;
import agh.chatanonim.model.Registration;
import agh.chatanonim.model.RegistrationStatus;

import agh.chatanonim.repository.MeetingRepository;
import agh.chatanonim.repository.RegistrationRepository;

import agh.chatanonim.security.HostPrincipal;

import agh.chatanonim.service.MeetingService;
import agh.chatanonim.service.RegistrationService;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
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
class HostRegistrationControllerTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private MeetingService meetingService;

    @Autowired
    private RegistrationService registrationService;

    @Autowired
    private MeetingRepository meetingRepository;

    @Autowired
    private RegistrationRepository registrationRepository;

    private MockMvc mockMvc;

    private HostPrincipal firstHost;
    private HostPrincipal secondHost;

    private Meeting meeting;
    private Registration registration;

    private static final String URL =
            "/api/host/meetings/{meetingId}/registrations";

    private static final String EMAIL =
            "student123@student.agh.edu.pl";

    @BeforeEach
    void setUp() {

        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        // Przygotowanie prowadzacych
        firstHost = createHost("first_host");
        secondHost = createHost("second_host");

        // Utworzenie spotkania
        meeting = meetingService.createMeeting(
                "Test zarzadzania zgloszeniami",
                firstHost.getHostId()
        );

        // Rejestracja uczestnika
        registration = registrationService.register(
                meeting.getId(),
                EMAIL
        );
    }

    // Przygotowanie testowego prowadzacego
    private HostPrincipal createHost(String username) {

        HostAccount account = new HostAccount(
                UUID.randomUUID(),
                username,
                "test_hash",
                true
        );

        return new HostPrincipal(account);
    }

    // Pobranie aktualnego zgloszenia z bazy
    private Registration getStoredRegistration() {

        return registrationRepository
                .findById(registration.getId())
                .orElseThrow();
    }

    // 1. Pobranie listy i akceptacja zgloszenia
    @Test
    void shouldReadAndAcceptRegistration() throws Exception {

        mockMvc.perform(
                        get(URL, meeting.getId())
                                .with(user(firstHost))
                )
                .andExpect(status().isOk())
                .andExpect(header().string(
                        "Cache-Control", "no-store"
                ))
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id")
                        .value(registration.getId().toString()))
                .andExpect(jsonPath("$[0].meetingId")
                        .value(meeting.getId().toString()))
                .andExpect(jsonPath("$[0].email").value(EMAIL))
                .andExpect(jsonPath("$[0].status").value("PENDING"))
                .andExpect(jsonPath("$[0].token").doesNotHaveJsonPath())
                .andExpect(jsonPath("$[0].anonymousId")
                        .doesNotHaveJsonPath());

        // Akceptacja uczestnika
        mockMvc.perform(
                        post(URL + "/{registrationId}/accept",
                                meeting.getId(),
                                registration.getId())
                                .with(user(firstHost))
                                .with(csrf())
                )
                .andExpect(status().isNoContent())
                .andExpect(content().string(""));

        // Sprawdzenie zapisu w PostgreSQL
        assertEquals(
                RegistrationStatus.ACCEPTED,
                getStoredRegistration().getStatus()
        );
    }

    // 2. Odrzucenie i blokada ponownej decyzji
    @Test
    void shouldRejectRegistrationAndPreventSecondDecision()
            throws Exception {

        mockMvc.perform(
                        post(URL + "/{registrationId}/reject",
                                meeting.getId(),
                                registration.getId())
                                .with(user(firstHost))
                                .with(csrf())
                )
                .andExpect(status().isNoContent());

        assertEquals(
                RegistrationStatus.REJECTED,
                getStoredRegistration().getStatus()
        );

        // Proba zaakceptowania odrzuconego zgloszenia
        mockMvc.perform(
                        post(URL + "/{registrationId}/accept",
                                meeting.getId(),
                                registration.getId())
                                .with(user(firstHost))
                                .with(csrf())
                )
                .andExpect(status().isConflict());

        // Status pozostaje bez zmian
        assertEquals(
                RegistrationStatus.REJECTED,
                getStoredRegistration().getStatus()
        );
    }

    // 3. Ochrona danych przed obcym prowadzacym
    @Test
    void shouldPreventAccessByAnotherHost() throws Exception {

        MvcResult result = mockMvc.perform(
                        get(URL, meeting.getId())
                                .with(user(secondHost))
                )
                .andExpect(status().isForbidden())
                .andReturn();

        String response =
                result.getResponse().getContentAsString();

        // Brak danych osobowych w odpowiedzi
        assertFalse(response.contains(EMAIL));
        assertFalse(response.contains(
                registration.getId().toString()
        ));

        // Proba akceptacji przez obcego prowadzacego
        mockMvc.perform(
                        post(URL + "/{registrationId}/accept",
                                meeting.getId(),
                                registration.getId())
                                .with(user(secondHost))
                                .with(csrf())
                )
                .andExpect(status().isForbidden());

        // Proba odrzucenia przez obcego prowadzacego
        mockMvc.perform(
                        post(URL + "/{registrationId}/reject",
                                meeting.getId(),
                                registration.getId())
                                .with(user(secondHost))
                                .with(csrf())
                )
                .andExpect(status().isForbidden());

        assertEquals(
                RegistrationStatus.PENDING,
                getStoredRegistration().getStatus()
        );
    }

    // 4. Ochrona przed podmiana ID zgloszenia
    @Test
    void shouldPreventRegistrationIdFromAnotherMeeting()
            throws Exception {

        // Drugie spotkanie tego samego prowadzacego
        Meeting secondMeeting = meetingService.createMeeting(
                "Drugie spotkanie",
                firstHost.getHostId()
        );

        // Uzycie zgloszenia z pierwszego spotkania
        mockMvc.perform(
                        post(URL + "/{registrationId}/accept",
                                secondMeeting.getId(),
                                registration.getId())
                                .with(user(firstHost))
                                .with(csrf())
                )
                .andExpect(status().isBadRequest());

        // Zgloszenie pozostaje nierozpatrzone
        assertEquals(
                RegistrationStatus.PENDING,
                getStoredRegistration().getStatus()
        );

        // Drugie spotkanie nadal nie posiada zgloszen
        assertTrue(
                registrationRepository
                        .findByMeetingId(secondMeeting.getId())
                        .isEmpty()
        );
    }

    // 5. Blokada dostepu do danych po rozpoczeciu czatu
    @Test
    void shouldPreventAccessAfterChatStarted()
            throws Exception {

        // Symulacja zmiany etapu spotkania
        meetingRepository.updateStatus(
                meeting.getId(),
                MeetingStatus.CHAT
        );

        MvcResult result = mockMvc.perform(
                        get(URL, meeting.getId())
                                .with(user(firstHost))
                )
                .andExpect(status().isConflict())
                .andReturn();

        // Brak adresu email w odpowiedzi
        assertFalse(
                result.getResponse()
                        .getContentAsString()
                        .contains(EMAIL)
        );

        // Brak mozliwosci akceptacji po rozpoczeciu czatu
        mockMvc.perform(
                        post(URL + "/{registrationId}/accept",
                                meeting.getId(),
                                registration.getId())
                                .with(user(firstHost))
                                .with(csrf())
                )
                .andExpect(status().isConflict());

        // Obcy prowadzacy nadal nie poznaje stanu spotkania
        mockMvc.perform(
                        get(URL, meeting.getId())
                                .with(user(secondHost))
                )
                .andExpect(status().isForbidden());
    }
}