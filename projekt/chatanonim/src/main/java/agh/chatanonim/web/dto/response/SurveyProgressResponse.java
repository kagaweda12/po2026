package agh.chatanonim.web.dto.response;

import java.util.Objects;
import java.util.UUID;

// Postep wypelniania ankiet dla prowadzacego
public record SurveyProgressResponse(

        UUID meetingId,
        int total,
        int submitted,
        int skipped,
        int pending

) {

    public SurveyProgressResponse {

        Objects.requireNonNull(meetingId);

        if (total < 0 || submitted < 0
                || skipped < 0 || pending < 0) {

            throw new IllegalArgumentException(
                    "Liczba ankiet nie moze byc ujemna"
            );
        }

        if ((long) submitted + skipped + pending != total) {

            throw new IllegalArgumentException(
                    "Niepoprawna suma ankiet"
            );
        }
    }
}