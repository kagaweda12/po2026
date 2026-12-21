package agh.chatanonim.model;

import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.List;
import java.util.ArrayList;

import static org.junit.jupiter.api.Assertions.*;

class MeetingReportTest {

    @Test
    void shouldCreateReport() {

        UUID meetingId = UUID.randomUUID();

        Message question = new Message(
                meetingId,
                4821,
                null,
                "Przykładowe pytanie"
        );

        Message answer = new Message(
                meetingId,
                null,
                question.getId(),
                "Przykładowa odpowiedź"
        );

        MeetingReport report = new MeetingReport(
                meetingId,
                List.of(question, answer),
                85.0,
                8,
                2
        );

        assertEquals(meetingId, report.getMeetingId());
        assertEquals(2, report.getMessages().size());
        assertEquals(Double.valueOf(85.0),
                report.getAverageScore());
        assertEquals(8, report.getSubmittedCount());
        assertEquals(2, report.getSkippedCount());
    }

    @Test
    void shouldCreateReportWithoutScores() {

        MeetingReport report = new MeetingReport(
                UUID.randomUUID(),
                List.of(),
                null,
                0,
                5
        );

        assertNull(report.getAverageScore());
        assertEquals(0, report.getSubmittedCount());
        assertEquals(5, report.getSkippedCount());
        assertTrue(report.getMessages().isEmpty());
    }

    @Test
    void shouldProtectReportMessages() {

        UUID meetingId = UUID.randomUUID();

        List<Message> messages = new ArrayList<>();

        messages.add(new Message(
                meetingId,
                4821,
                null,
                "Pytanie"
        ));

        MeetingReport report = new MeetingReport(
                meetingId,
                messages,
                80.0,
                1,
                0
        );

        messages.clear();

        assertEquals(1, report.getMessages().size());

        assertThrows(UnsupportedOperationException.class,
                () -> report.getMessages().clear());
    }
}