package agh.chatanonim.web.dto.response;

import agh.chatanonim.model.Meeting;
import agh.chatanonim.model.MeetingStatus;

import java.util.Objects;
import java.util.UUID;

// Informacje o spotkaniu zwracane klientowi
public record MeetingResponse(

        UUID id,
        String name,
        MeetingStatus status

) {

    // Zamiana modelu spotkania na odpowiedz API
    public static MeetingResponse from(Meeting meeting) {

        Objects.requireNonNull(meeting);

        return new MeetingResponse(
                meeting.getId(),
                meeting.getName(),
                meeting.getStatus()
        );
    }
}