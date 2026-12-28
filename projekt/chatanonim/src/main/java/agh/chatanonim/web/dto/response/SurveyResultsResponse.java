package agh.chatanonim.web.dto.response;

import java.util.List;
import java.util.Objects;
import java.util.UUID;

// Zbiorcze wyniki ankiety dla prowadzacego
public record SurveyResultsResponse(

        UUID meetingId,
        int submitted,
        Double averageScore,
        List<String> comments

) {

    public SurveyResultsResponse {

        Objects.requireNonNull(meetingId);
        Objects.requireNonNull(comments);

        if (submitted < 0) {

            throw new IllegalArgumentException(
                    "Niepoprawna liczba odpowiedzi"
            );
        }

        if (submitted == 0 && averageScore != null) {

            throw new IllegalArgumentException(
                    "Brak ocen do obliczenia sredniej"
            );
        }

        if (submitted > 0 && averageScore == null) {

            throw new IllegalArgumentException(
                    "Brak sredniej oceny"
            );
        }

        if (averageScore != null
                && (!Double.isFinite(averageScore)
                || averageScore < 0
                || averageScore > 100)) {

            throw new IllegalArgumentException(
                    "Niepoprawna srednia ocena"
            );
        }

        if (comments.size() > submitted) {

            throw new IllegalArgumentException(
                    "Za duzo komentarzy"
            );
        }

        // Zabezpieczenie listy przed modyfikacja
        comments = List.copyOf(comments);
    }
}