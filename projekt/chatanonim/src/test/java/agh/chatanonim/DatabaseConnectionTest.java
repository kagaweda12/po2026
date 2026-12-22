package agh.chatanonim;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class DatabaseConnectionTest {

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @Test
    void shouldConnectToDatabase() {

        String database = jdbcTemplate.queryForObject(
                "SELECT current_database()",
                String.class
        );

        String user = jdbcTemplate.queryForObject(
                "SELECT current_user",
                String.class
        );

        Long meetings = jdbcTemplate.queryForObject(
                "SELECT COUNT(*) FROM core.meeting",
                Long.class
        );

        assertEquals("chatanonim_test", database);
        assertEquals("chatanonim_app", user);
        assertNotNull(meetings);

        System.out.println("Baza danych: " + database);
        System.out.println("Uzytkownik: " + user);
        System.out.println("Liczba spotkan: " + meetings);
    }
}