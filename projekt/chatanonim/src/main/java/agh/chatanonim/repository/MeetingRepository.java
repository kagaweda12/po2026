package agh.chatanonim.repository;

import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class MeetingRepository {

    private final JdbcTemplate jdbcTemplate;

    private final RowMapper<Meeting> meetingRowMapper = (rs, rowNum) -> new Meeting(
            rs.getObject("id", UUID.class),
            rs.getString("name"),
            rs.getObject("host_id", UUID.class),
            MeetingStatus.valueOf(rs.getString("status"))
    );

    public MeetingRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void save(Meeting meeting) {
        String sql = """
                INSERT INTO core.meeting (id, name, host_id, status)
                VALUES (?, ?, ?, ?)
                """;
        jdbcTemplate.update(
                sql,
                meeting.getId(),
                meeting.getName(),
                meeting.getHostId(),
                meeting.getStatus().name()
        );
    }

    public Optional<Meeting> findById(UUID id) {
        String sql = """
                SELECT id, name, host_id, status
                FROM core.meeting
                WHERE id = ?
                """;
        List<Meeting> results = jdbcTemplate.query(sql, meetingRowMapper, id);
        return results.stream().findFirst();
    }

    // Pobranie spotkania nalezacego do prowadzacego
    public Optional<Meeting> findByIdAndHostId(
            UUID meetingId,
            UUID hostId) {

        String sql = """
            SELECT id, name, host_id, status
            FROM core.meeting
            WHERE id = ?
              AND host_id = ?
            """;

        return jdbcTemplate.query(
                sql,
                meetingRowMapper,
                meetingId,
                hostId
        ).stream().findFirst();
    }

    public List<Meeting> findByHostId(UUID hostId) {
        String sql = """
                SELECT id, name, host_id, status
                FROM core.meeting
                WHERE host_id = ?
                """;
        return jdbcTemplate.query(sql, meetingRowMapper, hostId);
    }

    public void updateStatus(UUID id, MeetingStatus status) {
        String sql = """
                UPDATE core.meeting
                SET status = ?
                WHERE id = ?
                """;
        jdbcTemplate.update(sql, status.name(), id);
    }
    // Zmiana statusu tylko wtedy, gdy poprzedni jest zgodny
    public boolean updateStatusIfCurrent(
            UUID id,
            MeetingStatus currentStatus,
            MeetingStatus newStatus) {

        String sql = """
            UPDATE core.meeting
            SET status = ?
            WHERE id = ?
              AND status = ?
            """;

        int rows = jdbcTemplate.update(
                sql,
                newStatus.name(),
                id,
                currentStatus.name()
        );

        return rows == 1;
    }
    // Pobranie spotkania z blokada na czas transakcji
    public Optional<Meeting> findByIdForUpdate(UUID id) {

        String sql = """
            SELECT id, name, host_id, status
            FROM core.meeting
            WHERE id = ?
            FOR UPDATE
            """;

        List<Meeting> results =
                jdbcTemplate.query(sql, meetingRowMapper, id);

        return results.stream().findFirst();
    }
    // Pobranie spotkania ze wspoldzielona blokada odczytu
    public Optional<Meeting> findByIdForShare(UUID id) {

        String sql = """
            SELECT id, name, host_id, status
            FROM core.meeting
            WHERE id = ?
            FOR SHARE
            """;

        List<Meeting> results = jdbcTemplate.query(
                sql, meetingRowMapper, id
        );

        return results.stream().findFirst();
    }
}