package agh.chatanonim.repository;

import agh.chatanonim.model.AnonymousParticipant;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;
import agh.chatanonim.model.BlockReason;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.Set;

@Repository
public class AnonymousParticipantRepository {

    private final JdbcTemplate jdbcTemplate;

    // Mapowanie rekordu PostgreSQL na obiekt Java
    private final RowMapper<AnonymousParticipant> participantRowMapper =
            (rs, rowNum) -> {

                String reason = rs.getString("block_reason");

                BlockReason blockReason = reason == null
                        ? null
                        : BlockReason.valueOf(reason);

                return new AnonymousParticipant(
                        rs.getObject("meeting_id", UUID.class),
                        rs.getInt("anonymous_id"),
                        rs.getString("token_hash"),
                        blockReason
                );
            };

    public AnonymousParticipantRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    // Zapis anonimowego uczestnika
    public void save(AnonymousParticipant participant) {

        String sql = """
                INSERT INTO session.anonymous_participant
                (meeting_id, anonymous_id, token_hash,
                 blocked, block_reason)
                VALUES (?, ?, ?, ?, ?)
                """;

        jdbcTemplate.update(
                sql,
                participant.getMeetingId(),
                participant.getAnonymousId(),
                participant.getTokenHash(),
                participant.isBlocked(),
                participant.getBlockReason() == null
                        ? null
                        : participant.getBlockReason().name()
        );
    }

    public Optional<AnonymousParticipant> findByMeetingIdAndTokenHash(UUID meetingId, String tokenHash) {
        String sql = """
                SELECT meeting_id, anonymous_id, token_hash, blocked, block_reason
                FROM session.anonymous_participant
                WHERE meeting_id = ? AND token_hash = ?
                """;
        List<AnonymousParticipant> results = jdbcTemplate.query(sql, participantRowMapper, meetingId, tokenHash);
        return results.stream().findFirst();
    }

    public Optional<AnonymousParticipant> findByMeetingIdAndAnonymousId(UUID meetingId, int anonymousId) {
        String sql = """
                SELECT meeting_id, anonymous_id, token_hash, blocked, block_reason
                FROM session.anonymous_participant
                WHERE meeting_id = ? AND anonymous_id = ?
                """;
        List<AnonymousParticipant> results = jdbcTemplate.query(sql, participantRowMapper, meetingId, anonymousId);
        return results.stream().findFirst();
    }

    public List<AnonymousParticipant> findByMeetingId(UUID meetingId) {
        String sql = """
                SELECT meeting_id, anonymous_id, token_hash, blocked, block_reason
                FROM session.anonymous_participant
                WHERE meeting_id = ?
                """;
        return jdbcTemplate.query(sql, participantRowMapper, meetingId);
    }

    // Zablokowanie uczestnika wraz z przyczyna
    public void blockParticipant(
            UUID meetingId,
            int anonymousId,
            BlockReason reason) {

        if (reason == null || reason == BlockReason.UNKNOWN) {

            throw new IllegalArgumentException(
                    "Nieprawidlowa przyczyna blokady"
            );
        }

        String sql = """
                UPDATE session.anonymous_participant
                SET blocked = TRUE,
                    block_reason = ?
                WHERE meeting_id = ?
                AND anonymous_id = ?
                AND blocked = FALSE
                """;

        jdbcTemplate.update(
                sql,
                reason.name(),
                meetingId,
                anonymousId
        );
    }

    // Proba zapisania uczestnika bez naruszania unikalnosci
    public boolean saveIfAbsent(
            AnonymousParticipant participant) {

        String sql = """
                INSERT INTO session.anonymous_participant
                (meeting_id, anonymous_id, token_hash,
                 blocked, block_reason)
                VALUES (?, ?, ?, ?, ?)
                ON CONFLICT DO NOTHING
                """;

        int rows = jdbcTemplate.update(
                sql,
                participant.getMeetingId(),
                participant.getAnonymousId(),
                participant.getTokenHash(),
                participant.isBlocked(),
                participant.getBlockReason() == null
                        ? null
                        : participant.getBlockReason().name()
        );

        return rows == 1;
    }
    // Pobranie anonimowych ID niezablokowanych uczestnikow
    public Set<Integer> findActiveParticipantIds(UUID meetingId) {

        String sql = """
            SELECT anonymous_id
            FROM session.anonymous_participant
            WHERE meeting_id = ?
            AND blocked = FALSE
            """;

        return Set.copyOf(
                jdbcTemplate.queryForList(
                        sql,
                        Integer.class,
                        meetingId
                )
        );
    }
}