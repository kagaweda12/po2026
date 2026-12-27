package agh.chatanonim.web.dto.response;

import agh.chatanonim.web.exception.ApiErrorCode;

import java.util.Objects;

// Jednolita odpowiedz API w przypadku bledu
public record ApiErrorResponse(

        int status,
        ApiErrorCode code,
        String message

) {

    public ApiErrorResponse {

        Objects.requireNonNull(code);

        if (status < 400 || status > 599) {
            throw new IllegalArgumentException(
                    "Nieprawidlowy kod HTTP"
            );
        }

        if (message == null || message.isBlank()) {
            throw new IllegalArgumentException(
                    "Komunikat bledu nie moze byc pusty"
            );
        }
    }
}