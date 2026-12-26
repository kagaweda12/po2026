package agh.chatanonim.repository;

import agh.chatanonim.model.Message;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public class MessageRepository {

    private final JdbcTemplate jdbcTemplate;

    private final RowMapper<Message> messageRowMapper = (rs, rowNum) -> new Message(
            rs.getObject("id", UUID.class),
            rs.getObject("meeting_id", UUID.class),
            rs.getObject("author_id", Integer.class),
            rs.getObject("reply_to_id", UUID.class),
            rs.getString("text")
    );

    public MessageRepository(JdbcTemplate jdbcTemplate) {
        this.jdbcTemplate = jdbcTemplate;
    }

    public void save(Message message) {
        String sql = """
                INSERT INTO session.message (id, meeting_id, author_id, reply_to_id, text)
                VALUES (?, ?, ?, ?, ?)
                """;
        jdbcTemplate.update(
                sql,
                message.getId(),
                message.getMeetingId(),
                message.getAuthorId(),
                message.getReplyToId(),
                message.getText()
        );
    }

    public Optional<Message> findById(UUID id) {
        String sql = """
                SELECT id, meeting_id, author_id, reply_to_id, text
                FROM session.message
                WHERE id = ?
                """;
        List<Message> results = jdbcTemplate.query(sql, messageRowMapper, id);
        return results.stream().findFirst();
    }

    // Pobranie historii wiadomosci w kolejnosci chronologicznej
    public List<Message> findByMeetingIdOrderByCreatedAtAsc(
            UUID meetingId) {

        String sql = """
            SELECT id, meeting_id, author_id, reply_to_id, text
            FROM session.message
            WHERE meeting_id = ?
            ORDER BY created_at ASC, message_order ASC
            """;

        return jdbcTemplate.query(
                sql, messageRowMapper, meetingId
        );
    }

    public int countRecentMessagesByAuthor(UUID meetingId, int authorId, int seconds) {
        String sql = """
                SELECT COUNT(*)
                FROM session.message
                WHERE meeting_id = ?
                  AND author_id = ?
                  AND created_at >= CURRENT_TIMESTAMP - (? * INTERVAL '1 second')
                """;
        Integer count = jdbcTemplate.queryForObject(sql, Integer.class, meetingId, authorId, seconds);
        return count != null ? count : 0;
    }
}
