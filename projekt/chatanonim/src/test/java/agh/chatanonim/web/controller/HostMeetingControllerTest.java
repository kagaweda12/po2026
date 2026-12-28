package agh.chatanonim.web.controller;

import agh.chatanonim.model.HostAccount;
import agh.chatanonim.model.Meeting;
import agh.chatanonim.repository.MeetingRepository;
import agh.chatanonim.security.HostPrincipal;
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

import tools.jackson.databind.ObjectMapper;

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
class HostMeetingControllerTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private MeetingService meetingService;

    @Autowired
    private MeetingRepository meetingRepository;

    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private static final String URL = "/api/host/meetings";

    private HostPrincipal firstHost;
    private HostPrincipal secondHost;

    @BeforeEach
    void setUp() {

        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();

        // Przygotowanie dwoch roznych prowadzacych
        firstHost = createHost("first_host");
        secondHost = createHost("second_host");
    }

    // Utworzenie testowej tozsamosci prowadzacego
    private HostPrincipal createHost(String username) {

        HostAccount account = new HostAccount(
                UUID.randomUUID(),
                username,
                "test_hash",
                true
        );

        return new HostPrincipal(account);
    }

    // 1. Utworzenie i pobranie wlasnego spotkania
    @Test
    void shouldCreateAndReadOwnMeeting() throws Exception {

        MvcResult result = mockMvc.perform(
                        post(URL)
                                .with(user(firstHost))
                                .with(csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "name": "Wyklad Java"
                                        }
                                        """)
                )
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").isNotEmpty())
                .andExpect(jsonPath("$.name").value("Wyklad Java"))
                .andExpect(jsonPath("$.status").value("REGISTRATION"))
                .andExpect(jsonPath("$.hostId").doesNotHaveJsonPath())
                .andReturn();

        UUID meetingId = UUID.fromString(
                objectMapper.readTree(
                        result.getResponse().getContentAsString()
                ).get("id").asString()
        );

        // Sprawdzenie wlasciciela w PostgreSQL
        Meeting stored = meetingRepository
                .findById(meetingId)
                .orElseThrow();

        assertEquals(firstHost.getHostId(), stored.getHostId());

        // Sprawdzenie adresu utworzonego spotkania
        assertEquals(
                URL + "/" + meetingId,
                result.getResponse().getHeader("Location")
        );

        // Pobranie szczegolow spotkania
        mockMvc.perform(
                        get(URL + "/{meetingId}", meetingId)
                                .with(user(firstHost))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(meetingId.toString()))
                .andExpect(jsonPath("$.name").value("Wyklad Java"))
                .andExpect(jsonPath("$.status").value("REGISTRATION"))
                .andExpect(jsonPath("$.hostId").doesNotHaveJsonPath());
    }

    // 2. Izolacja list spotkan prowadzacych
    @Test
    void shouldReturnOnlyOwnMeetings() throws Exception {

        Meeting firstMeeting = meetingService.createMeeting(
                "Matematyka",
                firstHost.getHostId()
        );

        Meeting secondMeeting = meetingService.createMeeting(
                "Elektronika",
                secondHost.getHostId()
        );

        // Lista pierwszego prowadzacego
        mockMvc.perform(
                        get(URL)
                                .with(user(firstHost))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id")
                        .value(firstMeeting.getId().toString()))
                .andExpect(jsonPath("$[0].name").value("Matematyka"))
                .andExpect(jsonPath("$[0].hostId").doesNotHaveJsonPath());

        // Lista drugiego prowadzacego
        mockMvc.perform(
                        get(URL)
                                .with(user(secondHost))
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].id")
                        .value(secondMeeting.getId().toString()))
                .andExpect(jsonPath("$[0].name").value("Elektronika"));
    }

    // 3. Ochrona dostepu do cudzego spotkania
    @Test
    void shouldRejectAccessToAnotherHostsMeeting()
            throws Exception {

        Meeting meeting = meetingService.createMeeting(
                "Prywatne spotkanie",
                firstHost.getHostId()
        );

        // Proba pobrania cudzego spotkania
        mockMvc.perform(
                        get(URL + "/{meetingId}", meeting.getId())
                                .with(user(secondHost))
                )
                .andExpect(status().isForbidden());

        // Nieistniejace spotkanie zwraca ten sam kod HTTP
        mockMvc.perform(
                        get(URL + "/{meetingId}", UUID.randomUUID())
                                .with(user(secondHost))
                )
                .andExpect(status().isForbidden());
    }

    // 4. Odrzucenie proby podmiany wlasciciela spotkania
    @Test
    void shouldRejectInjectedHostId() throws Exception {

        String request = """
                {
                    "name": "Testowe spotkanie",
                    "hostId": "%s"
                }
                """.formatted(secondHost.getHostId());

        mockMvc.perform(
                        post(URL)
                                .with(user(firstHost))
                                .with(csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content(request)
                )
                .andExpect(status().isBadRequest());

        // Spotkanie nie zostalo zapisane
        assertTrue(
                meetingRepository
                        .findByHostId(firstHost.getHostId())
                        .isEmpty()
        );

        assertTrue(
                meetingRepository
                        .findByHostId(secondHost.getHostId())
                        .isEmpty()
        );
    }

    // 5. Ochrona przed brakiem logowania i CSRF
    @Test
    void shouldRequireAuthenticationAndCsrf()
            throws Exception {

        // Pobieranie spotkan bez logowania
        mockMvc.perform(
                        get(URL)
                )
                .andExpect(status().isUnauthorized());

        // Tworzenie spotkania bez logowania
        mockMvc.perform(
                        post(URL)
                                .with(csrf())
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "name": "Test"
                                        }
                                        """)
                )
                .andExpect(status().isUnauthorized());

        // Zalogowany prowadzacy bez tokenu CSRF
        mockMvc.perform(
                        post(URL)
                                .with(user(firstHost))
                                .contentType(MediaType.APPLICATION_JSON)
                                .content("""
                                        {
                                            "name": "Test"
                                        }
                                        """)
                )
                .andExpect(status().isForbidden());

        // Brak nieautoryzowanego zapisu
        assertTrue(
                meetingRepository
                        .findByHostId(firstHost.getHostId())
                        .isEmpty()
        );
    }
}