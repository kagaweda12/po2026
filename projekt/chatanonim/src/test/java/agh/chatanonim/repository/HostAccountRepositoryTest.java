package agh.chatanonim.repository;

import org.junit.jupiter.api.Test;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import agh.chatanonim.model.HostAccount;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
@ActiveProfiles("test")
class HostAccountRepositoryTest {

    @Autowired
    private HostAccountRepository repository;

    // 4. Wyszukanie nieistniejacego loginu
    @Test
    void shouldReturnEmptyForUnknownUsername() {

        String username = "test_" + UUID.randomUUID();

        assertTrue(
                repository.findByUsername(username).isEmpty()
        );
    }

    // 5. Wyszukanie nieistniejacego identyfikatora
    @Test
    void shouldReturnEmptyForUnknownId() {

        assertTrue(
                repository.findById(UUID.randomUUID()).isEmpty()
        );
    }
    // 6. Sprawdzenie odczytu istniejacego konta
    @Test
    void shouldReadExistingHostAccount() {

        HostAccount account = repository
                .findByUsername("test_host")
                .orElseThrow();

        // Sprawdzenie danych konta
        assertNotNull(account.getId());
        assertEquals("test_host", account.getUsername());
        assertTrue(account.isEnabled());

        // Sprawdzenie formatu BCrypt
        assertEquals(60, account.getPasswordHash().length());

        assertTrue(
                account.getPasswordHash().startsWith("$2a$12$")
        );

        // Wyszukanie tego samego konta po UUID
        HostAccount foundById = repository
                .findById(account.getId())
                .orElseThrow();

        assertEquals(account.getId(), foundById.getId());

        assertEquals(
                account.getUsername(),
                foundById.getUsername()
        );

        assertTrue(
                account.getPasswordHash().equals(
                        foundById.getPasswordHash()
                )
        );
    }
}