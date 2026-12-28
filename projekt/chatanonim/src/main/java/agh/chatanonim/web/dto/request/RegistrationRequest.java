package agh.chatanonim.web.dto.request;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

// Dane potrzebne do rejestracji uczestnika
public record RegistrationRequest(

        @NotBlank(message = "Adres email nie moze byc pusty")
        @Email(message = "Niepoprawny format adresu email")
        String email

) {
}