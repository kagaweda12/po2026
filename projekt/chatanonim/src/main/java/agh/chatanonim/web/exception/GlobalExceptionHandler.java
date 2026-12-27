package agh.chatanonim.web.exception;

import agh.chatanonim.service.SpamDetectedException;
import agh.chatanonim.service.TokenDeliveryException;
import agh.chatanonim.web.dto.response.ApiErrorResponse;

import org.springframework.dao.DataAccessException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.method.annotation.MethodArgumentTypeMismatchException;

// Wspolna obsluga bledow REST API
@RestControllerAdvice
public class GlobalExceptionHandler {

    // Niepoprawne dane przekazane do serwisu
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidRequest() {

        return createError(
                HttpStatus.BAD_REQUEST,
                ApiErrorCode.INVALID_REQUEST,
                "Niepoprawne dane wejsciowe"
        );
    }

    // Blad walidacji DTO
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation() {

        return createError(
                HttpStatus.BAD_REQUEST,
                ApiErrorCode.VALIDATION_ERROR,
                "Niepoprawne dane formularza"
        );
    }

    // Niepoprawny format JSON
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidJson() {

        return createError(
                HttpStatus.BAD_REQUEST,
                ApiErrorCode.INVALID_REQUEST,
                "Niepoprawny format danych JSON"
        );
    }

    // Niepoprawny parametr, np. bledny UUID
    @ExceptionHandler(MethodArgumentTypeMismatchException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidParameter() {

        return createError(
                HttpStatus.BAD_REQUEST,
                ApiErrorCode.INVALID_REQUEST,
                "Niepoprawny parametr zadania"
        );
    }

    // Brak dostepu do zasobu
    @ExceptionHandler(SecurityException.class)
    public ResponseEntity<ApiErrorResponse> handleAccessDenied() {

        return createError(
                HttpStatus.FORBIDDEN,
                ApiErrorCode.ACCESS_DENIED,
                "Brak dostepu do zasobu"
        );
    }

    // Operacja niedozwolona w aktualnym stanie
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidState() {

        return createError(
                HttpStatus.CONFLICT,
                ApiErrorCode.INVALID_STATE,
                "Operacja niedozwolona w aktualnym stanie"
        );
    }

    // Przekroczenie limitu wiadomosci
    @ExceptionHandler(SpamDetectedException.class)
    public ResponseEntity<ApiErrorResponse> handleSpam() {

        return createError(
                HttpStatus.TOO_MANY_REQUESTS,
                ApiErrorCode.SPAM_DETECTED,
                "Przekroczono limit wiadomosci"
        );
    }

    // Problem z dostarczeniem tokenow
    @ExceptionHandler(TokenDeliveryException.class)
    public ResponseEntity<ApiErrorResponse> handleTokenDelivery() {

        return createError(
                HttpStatus.SERVICE_UNAVAILABLE,
                ApiErrorCode.TOKEN_DELIVERY_FAILED,
                "Nie udalo sie dostarczyc tokenow"
        );
    }

    // Blad komunikacji z baza danych
    @ExceptionHandler(DataAccessException.class)
    public ResponseEntity<ApiErrorResponse> handleDatabaseError() {

        return createError(
                HttpStatus.INTERNAL_SERVER_ERROR,
                ApiErrorCode.INTERNAL_ERROR,
                "Wewnetrzny blad serwera"
        );
    }

    // Wspolna metoda tworzaca odpowiedz HTTP
    private ResponseEntity<ApiErrorResponse> createError(
            HttpStatus status,
            ApiErrorCode code,
            String message) {

        ApiErrorResponse response = new ApiErrorResponse(
                status.value(),
                code,
                message
        );

        return ResponseEntity
                .status(status)
                .body(response);
    }
}