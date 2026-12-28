package agh.chatanonim.web.controller;

import agh.chatanonim.model.HostAccount;
import agh.chatanonim.repository.HostAccountRepository;
import agh.chatanonim.security.HostPrincipal;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;

import tools.jackson.databind.ObjectMapper;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.when;

import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@ActiveProfiles("test")
class AuthControllerTest {

    @Autowired
    private WebApplicationContext context;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private HostAccountRepository hostAccountRepository;

    private MockMvc mockMvc;

    private final ObjectMapper objectMapper = new ObjectMapper();

    private static final String USERNAME = "mock_host";

    // Fikcyjne haslo wylacznie do testow
    private static final String PASSWORD = "TestPassword123!";

    private final UUID hostId = UUID.randomUUID();

    @BeforeEach
    void setUp() {

        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    // Przygotowanie konta testowego
    private void prepareAccount(boolean enabled) {

        HostAccount account = new HostAccount(
                hostId,
                USERNAME,
                passwordEncoder.encode(PASSWORD),
                enabled
        );

        when(hostAccountRepository.findByUsername(USERNAME))
                .thenReturn(Optional.of(account));
    }

    // Dane potrzebne do wykonania zadania
    private record CsrfData(
            MockHttpSession session,
            String headerName,
            String token
    ) {
    }

    // Pobranie rzeczywistego tokenu CSRF
    private CsrfData getCsrf(MockHttpSession session)
            throws Exception {

        var request = get("/api/auth/csrf");

        if (session != null) {
            request.session(session);
        }

        MvcResult result = mockMvc.perform(request)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.headerName").isNotEmpty())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andReturn();

        var json = objectMapper.readTree(
                result.getResponse().getContentAsString()
        );

        MockHttpSession currentSession =
                (MockHttpSession) result.getRequest()
                        .getSession(false);

        assertNotNull(currentSession);

        return new CsrfData(
                currentSession,
                json.get("headerName").asString(),
                json.get("token").asString()
        );
    }

    // Poprawne logowanie prowadzacego
    private MockHttpSession login() throws Exception {

        CsrfData csrf = getCsrf(null);

        String previousSessionId = csrf.session().getId();

        MvcResult result = mockMvc.perform(
                        post("/api/auth/login")
                                .session(csrf.session())

                                // Symulacja prawidlowej sesji klienta
                                .with(request -> {

                                    request.setRequestedSessionId(
                                            previousSessionId
                                    );

                                    request.setRequestedSessionIdValid(true);
                                    request.setRequestedSessionIdFromCookie(true);

                                    return request;
                                })

                                .header(csrf.headerName(), csrf.token())
                                .param("username", USERNAME)
                                .param("password", PASSWORD)
                )
                .andExpect(status().isNoContent())
                .andReturn();

        MockHttpSession session =
                (MockHttpSession) result.getRequest()
                        .getSession(false);

        assertNotNull(session);

        // Ochrona przed Session Fixation
        assertNotEquals(previousSessionId, session.getId());

        return session;
    }

    // 1. Pelny cykl logowania i wylogowania
    @Test
    void shouldLoginReadIdentityAndLogout() throws Exception {

        prepareAccount(true);

        MockHttpSession session = login();

        // Sprawdzenie zapisanej tozsamosci
        SecurityContext securityContext =
                (SecurityContext) session.getAttribute(
                        HttpSessionSecurityContextRepository
                                .SPRING_SECURITY_CONTEXT_KEY
                );

        assertNotNull(securityContext);

        HostPrincipal principal = assertInstanceOf(
                HostPrincipal.class,
                securityContext.getAuthentication().getPrincipal()
        );

        assertEquals(hostId, principal.getHostId());

        // Hash nie powinien pozostac w sesji
        assertNull(principal.getPassword());

        // Pobranie danych zalogowanego prowadzacego
        mockMvc.perform(
                        get("/api/auth/me")
                                .session(session)
                )
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.username").value(USERNAME))
                .andExpect(jsonPath("$.password").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.passwordHash").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.hostId").doesNotHaveJsonPath())
                .andExpect(jsonPath("$.id").doesNotHaveJsonPath());

        // Pobranie nowego tokenu po logowaniu
        CsrfData csrf = getCsrf(session);

        // Wylogowanie
        mockMvc.perform(
                        post("/api/auth/logout")
                                .session(session)
                                .header(csrf.headerName(), csrf.token())
                )
                .andExpect(status().isNoContent())
                .andExpect(cookie().maxAge("JSESSIONID", 0));

        // Sprawdzenie uniewaznienia sesji
        assertTrue(session.isInvalid());

        // Brak dostepu po wylogowaniu
        mockMvc.perform(
                        get("/api/auth/me")
                )
                .andExpect(status().isUnauthorized());
    }

    // 2. Nieprawidlowe haslo
    @Test
    void shouldRejectIncorrectPassword() throws Exception {

        prepareAccount(true);

        CsrfData csrf = getCsrf(null);

        mockMvc.perform(
                        post("/api/auth/login")
                                .session(csrf.session())
                                .header(csrf.headerName(), csrf.token())
                                .param("username", USERNAME)
                                .param("password", "WrongPassword123!")
                )
                .andExpect(status().isUnauthorized())
                .andExpect(content().string(""));

        mockMvc.perform(
                        get("/api/auth/me")
                                .session(csrf.session())
                )
                .andExpect(status().isUnauthorized());
    }

    // 3. Nieistniejacy uzytkownik
    @Test
    void shouldRejectUnknownUsername() throws Exception {

        when(hostAccountRepository.findByUsername("unknown_host"))
                .thenReturn(Optional.empty());

        CsrfData csrf = getCsrf(null);

        mockMvc.perform(
                        post("/api/auth/login")
                                .session(csrf.session())
                                .header(csrf.headerName(), csrf.token())
                                .param("username", "unknown_host")
                                .param("password", PASSWORD)
                )
                .andExpect(status().isUnauthorized())
                .andExpect(content().string(""));
    }

    // 4. Wylaczone konto prowadzacego
    @Test
    void shouldRejectDisabledAccount() throws Exception {

        prepareAccount(false);

        CsrfData csrf = getCsrf(null);

        mockMvc.perform(
                        post("/api/auth/login")
                                .session(csrf.session())
                                .header(csrf.headerName(), csrf.token())
                                .param("username", USERNAME)
                                .param("password", PASSWORD)
                )
                .andExpect(status().isUnauthorized())
                .andExpect(content().string(""));
    }

    // 5. Logowanie bez tokenu CSRF
    @Test
    void shouldRejectLoginWithoutCsrf() throws Exception {

        mockMvc.perform(
                        post("/api/auth/login")
                                .param("username", USERNAME)
                                .param("password", PASSWORD)
                )
                .andExpect(status().isForbidden());
    }

    // 6. Wylogowanie bez tokenu CSRF
    @Test
    void shouldRejectLogoutWithoutCsrf() throws Exception {

        prepareAccount(true);

        MockHttpSession session = login();

        mockMvc.perform(
                        post("/api/auth/logout")
                                .session(session)
                )
                .andExpect(status().isForbidden());

        // Nieudane wylogowanie nie niszczy sesji
        assertFalse(session.isInvalid());

        mockMvc.perform(
                        get("/api/auth/me")
                                .session(session)
                )
                .andExpect(status().isOk());
    }
}