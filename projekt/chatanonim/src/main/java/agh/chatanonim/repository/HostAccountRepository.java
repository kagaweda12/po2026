package agh.chatanonim.repository;

import agh.chatanonim.model.HostAccount;

import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public class HostAccountRepository {

    private final JdbcTemplate jdbcTemplate;

    // Konstruktor
    public HostAccountRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // Zamiana wiersza z bazy na obiekt Java
    private static final RowMapper<HostAccount> ROW_MAPPER =
            (rs, rowNum) -> new HostAccount(
                    rs.getObject("id", UUID.class),
                    rs.getString("username"),
                    rs.getString("password_hash"),
                    rs.getBoolean("enabled")
            );

    // Wyszukiwanie konta po loginie
    public Optional<HostAccount> findByUsername(String username) {

        if (username == null || username.isBlank()) {
            return Optional.empty();
        }

        String sql = """
                SELECT id, username, password_hash, enabled
                FROM core.host_account
                WHERE username = ?
                """;

        return jdbcTemplate.query(
                sql,
                ROW_MAPPER,
                username
        ).stream().findFirst();
    }

    // Wyszukiwanie konta po identyfikatorze
    public Optional<HostAccount> findById(UUID id) {

        if (id == null) {
            return Optional.empty();
        }

        String sql = """
                SELECT id, username, password_hash, enabled
                FROM core.host_account
                WHERE id = ?
                """;

        return jdbcTemplate.query(
                sql,
                ROW_MAPPER,
                id
        ).stream().findFirst();
    }
}