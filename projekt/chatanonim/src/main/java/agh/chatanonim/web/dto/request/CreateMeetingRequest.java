package agh.chatanonim.web.dto.request;

import jakarta.validation.constraints.NotBlank;

// Dane potrzebne do utworzenia spotkania
public record CreateMeetingRequest(

        @NotBlank(message = "Nazwa spotkania nie moze byc pusta")
        String name

) {
}