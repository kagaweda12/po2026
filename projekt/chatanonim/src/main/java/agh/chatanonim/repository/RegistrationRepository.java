package agh.chatanonim.repository;

import agh.chatanonim.model.Registration;
import agh.chatanonim.model.RegistrationStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class RegistrationRepository {

    private final JdbcTemplate jdbcTemplate;

    private final RowMapper<Registration> registrationRowMapper = (rs, rowNum) -> new Registration(
            rs.getObject("id", UUID.class),
            rs.getObject("meeting_id", UUID.class),
            rs.getString("email"),
            RegistrationStatus.valueOf(rs.getString("status"))
    );

    public RegistrationRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void save(Registration registration) {
        String sql = """
                INSERT INTO registration.registration (id, meeting_id, email, status)
                VALUES (?, ?, ?, ?)
                """;
        jdbcTemplate.update(
                sql,
                registration.getId(),
                registration.getMeetingId(),
                registration.getEmail().toLowerCase(),
                registration.getStatus().name()
        );
    }

    public Optional<Registration> findById(UUID id) {
        String sql = """
                SELECT id, meeting_id, email, status
                FROM registration.registration
                WHERE id = ?
                """;
        List<Registration> results = jdbcTemplate.query(sql, registrationRowMapper, id);
        return results.stream().findFirst();
    }

    public List<Registration> findByMeetingId(UUID meetingId) {
        String sql = """
                SELECT id, meeting_id, email, status
                FROM registration.registration
                WHERE meeting_id = ?
                """;
        return jdbcTemplate.query(sql, registrationRowMapper, meetingId);
    }

    public List<Registration> findByMeetingIdAndStatus(UUID meetingId, RegistrationStatus status) {
        String sql = """
                SELECT id, meeting_id, email, status
                FROM registration.registration
                WHERE meeting_id = ? AND status = ?
                """;
        return jdbcTemplate.query(sql, registrationRowMapper, meetingId, status.name());
    }

    public boolean existsByMeetingIdAndEmail(UUID meetingId, String email) {
        String sql = """
                SELECT COUNT(*)
                FROM registration.registration
                WHERE meeting_id = ? AND email = ?
                """;
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, meetingId, email.toLowerCase());
        return count != null && count > 0;
    }

    public void updateStatus(UUID id, RegistrationStatus status) {
        String sql = """
                UPDATE registration.registration
                SET status = ?
                WHERE id = ?
                """;
        jdbcTemplate.update(sql, status.name(), id);
    }
    public int deleteByMeetingId(UUID meetingId) {

        String sql = """
            DELETE FROM registration.registration
            WHERE meeting_id = ?
            """;

        return jdbcTemplate.update(sql, meetingId);
    }
}
