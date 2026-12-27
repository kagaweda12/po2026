package agh.chatanonim.web.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

// Dane przesylane podczas wypelniania ankiety
public record SubmitSurveyRequest(

        @NotNull(message = "Ocena jest wymagana")
        @Min(value = 0, message = "Minimalna ocena to 0")
        @Max(value = 100, message = "Maksymalna ocena to 100")
        Integer score,

        @Size(
                max = 2000,
                message = "Komentarz moze miec maksymalnie 2000 znakow"
        )
        String comment

) {
}