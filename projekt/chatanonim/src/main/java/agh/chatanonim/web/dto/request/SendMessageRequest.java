package agh.chatanonim.web.dto.request;

import jakarta.validation.constraints.NotBlank;

// Dane potrzebne do wyslania wiadomosci
public record SendMessageRequest(

        @NotBlank(message = "Tresc wiadomosci nie moze byc pusta")
        String text

) {
}