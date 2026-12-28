package agh.chatanonim.repository;

import agh.chatanonim.model.Survey;
import agh.chatanonim.model.SurveyStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class SurveyRepository {

    private final JdbcTemplate jdbcTemplate;

    private final RowMapper<Survey> surveyRowMapper = (rs, rowNum) -> new Survey(
            rs.getObject("meeting_id", UUID.class),
            rs.getInt("anonymous_id"),
            rs.getObject("score", Integer.class),
            rs.getString("comment"),
            SurveyStatus.valueOf(rs.getString("status"))
    );

    public SurveyRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void save(Survey survey) {
        String sql = """
                INSERT INTO session.survey (meeting_id, anonymous_id, score, comment, status)
                VALUES (?, ?, ?, ?, ?)
                """;
        jdbcTemplate.update(
                sql,
                survey.getMeetingId(),
                survey.getAnonymousId(),
                survey.getScore(),
                survey.getComment(),
                survey.getStatus().name()
        );
    }

    public boolean update(Survey survey) {

        String sql = """
            UPDATE session.survey
            SET score = ?, comment = ?, status = ?
            WHERE meeting_id = ?
              AND anonymous_id = ?
              AND status = 'PENDING'
            """;

        int rows = jdbcTemplate.update(
                sql,
                survey.getScore(),
                survey.getComment(),
                survey.getStatus().name(),
                survey.getMeetingId(),
                survey.getAnonymousId()
        );

        return rows == 1;
    }

    public Optional<Survey> findByMeetingIdAndAnonymousId(UUID meetingId, int anonymousId) {
        String sql = """
                SELECT meeting_id, anonymous_id, score, comment, status
                FROM session.survey
                WHERE meeting_id = ? AND anonymous_id = ?
                """;
        List<Survey> results = jdbcTemplate.query(sql, surveyRowMapper, meetingId, anonymousId);
        return results.stream().findFirst();
    }

    public List<Survey> findByMeetingId(UUID meetingId) {
        String sql = """
                SELECT meeting_id, anonymous_id, score, comment, status
                FROM session.survey
                WHERE meeting_id = ?
                """;
        return jdbcTemplate.query(sql, surveyRowMapper, meetingId);
    }

    public boolean areAllSurveysCompleted(UUID meetingId) {
        String sql = """
                SELECT COUNT(*)
                FROM session.survey
                WHERE meeting_id = ? AND status = 'PENDING'
                """;
        Integer pendingCount = jdbcTemplate.queryForObject(sql, Integer.class, meetingId);
        return pendingCount != null && pendingCount == 0;
    }
    // Tworzenie ankiet dla niezablokowanych uczestnikow
    public int createSurveysForMeeting(UUID meetingId) {

        String sql = """
            INSERT INTO session.survey (
                meeting_id,
                anonymous_id,
                status
            )
            SELECT
                meeting_id,
                anonymous_id,
                'PENDING'
            FROM session.anonymous_participant
            WHERE meeting_id = ?
              AND blocked = FALSE
            """;

        return jdbcTemplate.update(sql, meetingId);
    }
}
