package agh.chatanonim.config;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.security.test.web.servlet.setup.SecurityMockMvcConfigurers.springSecurity;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@ActiveProfiles("test")
@Import(SecurityConfigTest.TestController.class)
class SecurityConfigTest {

    @Autowired
    private WebApplicationContext context;

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {

        mockMvc = MockMvcBuilders
                .webAppContextSetup(context)
                .apply(springSecurity())
                .build();
    }

    // Kontroler dostepny na potrzeby testow
    @RestController
    static class TestController {

        @GetMapping("/api/host/security-test")
        public String read() {
            return "OK";
        }

        @PostMapping("/api/host/security-test")
        public String write() {
            return "OK";
        }
    }

    // 1. Brak dostepu bez logowania
    @Test
    void shouldRejectUnauthenticatedHost() throws Exception {

        mockMvc.perform(
                get("/api/host/security-test")
        ).andExpect(status().isUnauthorized());
    }

    // 2. Brak dostepu bez roli prowadzacego
    @Test
    void shouldRejectUserWithoutHostRole() throws Exception {

        mockMvc.perform(
                get("/api/host/security-test")
                        .with(user("test_user").roles("USER"))
        ).andExpect(status().isForbidden());
    }

    // 3. Ochrona operacji przed brakiem CSRF
    @Test
    void shouldProtectHostOperationsWithCsrf() throws Exception {

        mockMvc.perform(
                post("/api/host/security-test")
                        .with(user("test_host").roles("HOST"))
        ).andExpect(status().isForbidden());

        mockMvc.perform(
                post("/api/host/security-test")
                        .with(user("test_host").roles("HOST"))
                        .with(csrf())
        ).andExpect(status().isOk());
    }

    // 4. Blokowanie nieznanych endpointow
    @Test
    void shouldRejectUnknownEndpoints() throws Exception {

        mockMvc.perform(
                get("/api/unknown/security-test")
                        .with(user("test_host").roles("HOST"))
        ).andExpect(status().isForbidden());
    }
}