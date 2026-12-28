package agh.chatanonim.web.controller;

import agh.chatanonim.model.HostAccount;
import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;
import agh.chatanonim.model.Registration;

import agh.chatanonim.repository.AnonymousParticipantRepository;
import agh.chatanonim.repository.MeetingRepository;
import agh.chatanonim.repository.RegistrationRepository;

import agh.chatanonim.security.HostPrincipal;

import agh.chatanonim.service.MeetingService;
import agh.chatanonim.service.RegistrationService;
import agh.chatanonim.service.TestTokenDeliveryService;
import agh.chatanonim.service.TokenService;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import tools.jackson.databind.ObjectMapper;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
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

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
@Transactional
@Import(TestTokenDeliveryService.class)
class MeetingStartControllerTest {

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

    @Autowired
    private AnonymousParticipantRepository participantRepository;

    @Autowired
    private TestTokenDeliveryService tokenDeliveryService;

    @Autowired
    private TokenService tokenService;

    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    private HostPrincipal host;
    private Meeting meeting;

    private static final String URL =
            "/api/host/meetings/{meetingId}/start";

    private static final String EMAIL =
            "student1@student.agh.edu.pl";

    @BeforeEach
    void setUp() {

        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        // Wyczyszczenie symulatora poczty
        tokenDeliveryService.reset();

        // Przygotowanie prowadzacego
        host = createHost("test_host");

        // Utworzenie spotkania
        meeting = meetingService.createMeeting(
                "Test rozpoczecia spotkania",
                host.getHostId()
        );
    }

    @AfterEach
    void cleanUp() {

        // Usuniecie testowych tokenow z pamieci
        tokenDeliveryService.reset();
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

    // Rejestracja i akceptacja uczestnika
    private void addAcceptedRegistration(String email) {

        Registration registration = registrationService.register(
                meeting.getId(),
                email
        );

        registrationService.acceptRegistration(
                meeting.getId(),
                registration.getId(),
                host.getHostId()
        );
    }

    // Pobranie aktualnego statusu spotkania
    private MeetingStatus getMeetingStatus() {

        return meetingRepository
                .findById(meeting.getId())
                .orElseThrow()
                .getStatus();
    }

    // Publiczna rejestracja uczestnika przez REST API
    private void registerThroughApi(UUID meetingId, String email)
            throws Exception {

        String request = """
            {
                "email": "%s"
            }
            """.formatted(email);

        mockMvc.perform(
                        post("/api/meetings/{meetingId}/registrations",
                                meetingId)
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(request)
                )
                .andExpect(status().isAccepted())
                .andExpect(content().string(""));
    }

    // 1. Pelny proces od utworzenia spotkania do anonimizacji
    @Test
    void shouldStartMeetingAndRemoveRegistrations()
            throws Exception {

        // Utworzenie spotkania przez REST API
        MvcResult created = mockMvc.perform(
                        post("/api/host/meetings")
                                .with(user(host))
                                .with(csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                    {
                                        "name": "Wyklad testowy API"
                                    }
                                    """)
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("REGISTRATION"))
                .andReturn();

        UUID meetingId = UUID.fromString(
                objectMapper.readTree(
                        created.getResponse().getContentAsString()
                ).get("id").asString()
        );

        // Rejestracja trzech uczestnikow
        registerThroughApi(meetingId, EMAIL);

        registerThroughApi(
                meetingId,
                "student2@student.agh.edu.pl"
        );

        registerThroughApi(
                meetingId,
                "student3@student.agh.edu.pl"
        );

        // Pobranie listy zgloszen
        String registrationsUrl =
                "/api/host/meetings/{meetingId}/registrations";

        MvcResult registrations = mockMvc.perform(
                        get(registrationsUrl, meetingId)
                                .with(user(host))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(3))
                .andReturn();

        var json = objectMapper.readTree(
                registrations.getResponse().getContentAsString()
        );

        UUID acceptedId = null;
        UUID rejectedId = null;

        // Wyszukanie zgloszen bez zaleznosci od kolejnosci
        for (var entry : json) {

            String email = entry.get("email").asString();

            if (EMAIL.equals(email)) {

                acceptedId = UUID.fromString(
                        entry.get("id").asString()
                );
            }

            if ("student2@student.agh.edu.pl".equals(email)) {

                rejectedId = UUID.fromString(
                        entry.get("id").asString()
                );
            }
        }

        assertNotNull(acceptedId);
        assertNotNull(rejectedId);

        // Akceptacja pierwszego uczestnika
        mockMvc.perform(
                        post(registrationsUrl + "/{id}/accept",
                                meetingId, acceptedId)
                                .with(user(host))
                                .with(csrf())
                )
                .andExpect(status().isNoContent());

        // Odrzucenie drugiego uczestnika
        mockMvc.perform(
                        post(registrationsUrl + "/{id}/reject",
                                meetingId, rejectedId)
                                .with(user(host))
                                .with(csrf())
                )
                .andExpect(status().isNoContent());

        // Trzeci uczestnik pozostaje oczekujacy

        // Uruchomienie spotkania
        mockMvc.perform(
                        post(URL, meetingId)
                                .with(user(host))
                                .with(csrf())
                )
                .andExpect(status().isNoContent())
                .andExpect(content().string(""))
                .andExpect(header().string(
                        "Cache-Control", "no-store"
                ));

        // Sprawdzenie statusu spotkania
        Meeting startedMeeting = meetingRepository
                .findById(meetingId)
                .orElseThrow();

        assertEquals(
                MeetingStatus.CHAT,
                startedMeeting.getStatus()
        );

        // Usuniecie wszystkich danych rejestracyjnych
        assertTrue(
                registrationRepository
                        .findByMeetingId(meetingId)
                        .isEmpty()
        );

        // Utworzenie jednego anonimowego uczestnika
        assertEquals(
                1,
                participantRepository
                        .findByMeetingId(meetingId)
                        .size()
        );

        // Sprawdzenie wysylki tokenu
        var sentTokens = tokenDeliveryService.getSentTokens();

        assertEquals(1, sentTokens.size());

        var sentToken = sentTokens.get(0);

        assertEquals(EMAIL, sentToken.email());
        assertEquals(meetingId, sentToken.meetingId());

        assertTrue(
                tokenService.isValidTokenFormat(
                        sentToken.token()
                )
        );

        // Weryfikacja zapisu hasha tokenu
        String tokenHash = tokenService.hashToken(
                sentToken.token()
        );

        assertTrue(
                participantRepository
                        .findByMeetingIdAndTokenHash(
                                meetingId,
                                tokenHash
                        )
                        .isPresent()
        );

        // Brak dostepu do zgloszen po rozpoczeciu czatu
        mockMvc.perform(
                        get(registrationsUrl, meetingId)
                                .with(user(host))
                )
                .andExpect(status().isConflict());

        // Brak mozliwosci ponownego rozpoczecia
        mockMvc.perform(
                        post(URL, meetingId)
                                .with(user(host))
                                .with(csrf())
                )
                .andExpect(status().isConflict());

        // Brak ponownej wysylki tokenow
        assertEquals(
                1,
                tokenDeliveryService.getSentTokens().size()
        );
    }

    // 2. Blokada uruchomienia przez obcego prowadzacego
    @Test
    void shouldRejectStartingMeetingByAnotherHost()
            throws Exception {

        addAcceptedRegistration(EMAIL);

        HostPrincipal otherHost = createHost("other_host");

        mockMvc.perform(
                        post(URL, meeting.getId())
                                .with(user(otherHost))
                                .with(csrf())
                )
                .andExpect(status().isForbidden());

        // Spotkanie pozostaje w fazie rejestracji
        assertEquals(
                MeetingStatus.REGISTRATION,
                getMeetingStatus()
        );

        // Brak wyslanych tokenow
        assertTrue(
                tokenDeliveryService.getSentTokens().isEmpty()
        );

        // Zgloszenie nie zostalo usuniete
        assertEquals(
                1,
                registrationRepository
                        .findByMeetingId(meeting.getId())
                        .size()
        );

        // Brak anonimowych uczestnikow
        assertTrue(
                participantRepository
                        .findByMeetingId(meeting.getId())
                        .isEmpty()
        );
    }

    // 3. Brak zaakceptowanych uczestnikow
    @Test
    void shouldRejectStartWithoutAcceptedParticipants()
            throws Exception {

        // Zgloszenie oczekujace na decyzje
        registrationService.register(
                meeting.getId(),
                EMAIL
        );

        mockMvc.perform(
                        post(URL, meeting.getId())
                                .with(user(host))
                                .with(csrf())
                )
                .andExpect(status().isConflict());

        assertEquals(
                MeetingStatus.REGISTRATION,
                getMeetingStatus()
        );

        assertTrue(
                tokenDeliveryService.getSentTokens().isEmpty()
        );

        assertTrue(
                participantRepository
                        .findByMeetingId(meeting.getId())
                        .isEmpty()
        );
    }

    // 4. Awaria mechanizmu wysylania tokenow
    @Test
    void shouldReturnServiceUnavailableOnDeliveryFailure()
            throws Exception {

        addAcceptedRegistration(EMAIL);

        // Symulacja awarii przy pierwszej wysylce
        tokenDeliveryService.failAtAttempt(1);

        MvcResult result = mockMvc.perform(
                        post(URL, meeting.getId())
                                .with(user(host))
                                .with(csrf())
                )
                .andExpect(status().isServiceUnavailable())
                .andReturn();

        String response =
                result.getResponse().getContentAsString();

        // Brak danych osobowych w odpowiedzi bledu
        assertFalse(response.contains(EMAIL));

        // Token nie zostal wyslany
        assertTrue(
                tokenDeliveryService.getSentTokens().isEmpty()
        );

        // Spotkanie nie zostalo uruchomione
        assertEquals(
                MeetingStatus.REGISTRATION,
                getMeetingStatus()
        );
    }
}