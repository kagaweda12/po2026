package agh.chatanonim.repository;

import agh.chatanonim.model.AnonymousParticipant;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class AnonymousParticipantRepository {

    private final JdbcTemplate jdbcTemplate;

    private final RowMapper<AnonymousParticipant> participantRowMapper = (rs, rowNum) -> new AnonymousParticipant(
            rs.getObject("meeting_id", UUID.class),
            rs.getInt("anonymous_id"),
            rs.getString("token_hash"),
            rs.getBoolean("blocked")
    );

    public AnonymousParticipantRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void save(AnonymousParticipant participant) {
        String sql = """
                INSERT INTO session.anonymous_participant (meeting_id, anonymous_id, token_hash, blocked)
                VALUES (?, ?, ?, ?)
                """;
        jdbcTemplate.update(
                sql,
                participant.getMeetingId(),
                participant.getAnonymousId(),
                participant.getTokenHash(),
                participant.isBlocked()
        );
    }

    public Optional<AnonymousParticipant> findByMeetingIdAndTokenHash(UUID meetingId, String tokenHash) {
        String sql = """
                SELECT meeting_id, anonymous_id, token_hash, blocked
                FROM session.anonymous_participant
                WHERE meeting_id = ? AND token_hash = ?
                """;
        List<AnonymousParticipant> results = jdbcTemplate.query(sql, participantRowMapper, meetingId, tokenHash);
        return results.stream().findFirst();
    }

    public Optional<AnonymousParticipant> findByMeetingIdAndAnonymousId(UUID meetingId, int anonymousId) {
        String sql = """
                SELECT meeting_id, anonymous_id, token_hash, blocked
                FROM session.anonymous_participant
                WHERE meeting_id = ? AND anonymous_id = ?
                """;
        List<AnonymousParticipant> results = jdbcTemplate.query(sql, participantRowMapper, meetingId, anonymousId);
        return results.stream().findFirst();
    }

    public List<AnonymousParticipant> findByMeetingId(UUID meetingId) {
        String sql = """
                SELECT meeting_id, anonymous_id, token_hash, blocked
                FROM session.anonymous_participant
                WHERE meeting_id = ?
                """;
        return jdbcTemplate.query(sql, participantRowMapper, meetingId);
    }

    public void blockParticipant(UUID meetingId, int anonymousId) {
        String sql = """
                UPDATE session.anonymous_participant
                SET blocked = TRUE
                WHERE meeting_id = ? AND anonymous_id = ?
                """;
        jdbcTemplate.update(sql, meetingId, anonymousId);
    }
    // Proba zapisania uczestnika bez naruszania unikalnosci
    public boolean saveIfAbsent(AnonymousParticipant participant) {

        String sql = """
            INSERT INTO session.anonymous_participant
            (meeting_id, anonymous_id, token_hash, blocked)
            VALUES (?, ?, ?, ?)
            ON CONFLICT DO NOTHING
            """;

        int rows = jdbcTemplate.update(
                sql,
                participant.getMeetingId(),
                participant.getAnonymousId(),
                participant.getTokenHash(),
                participant.isBlocked()
        );

        return rows == 1;
    }
}
