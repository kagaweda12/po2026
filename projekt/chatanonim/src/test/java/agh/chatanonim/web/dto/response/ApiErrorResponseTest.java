package agh.chatanonim.web.dto.response;

import agh.chatanonim.web.exception.ApiErrorCode;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class ApiErrorResponseTest {

    @Test
    void shouldCreateValidErrorResponse() {

        ApiErrorResponse response =
                new ApiErrorResponse(
                        403,
                        ApiErrorCode.ACCESS_DENIED,
                        "Brak dostepu"
                );

        assertEquals(403, response.status());

        assertEquals(
                ApiErrorCode.ACCESS_DENIED,
                response.code()
        );

        assertEquals("Brak dostepu", response.message());
    }

    @Test
    void shouldAcceptMinimumErrorStatus() {

        ApiErrorResponse response =
                new ApiErrorResponse(
                        400,
                        ApiErrorCode.INVALID_REQUEST,
                        "Niepoprawne zadanie"
                );

        assertEquals(400, response.status());
    }

    @Test
    void shouldAcceptMaximumErrorStatus() {

        ApiErrorResponse response =
                new ApiErrorResponse(
                        599,
                        ApiErrorCode.INTERNAL_ERROR,
                        "Blad serwera"
                );

        assertEquals(599, response.status());
    }

    @Test
    void shouldRejectStatusBelow400() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ApiErrorResponse(
                        399,
                        ApiErrorCode.INVALID_REQUEST,
                        "Blad"
                )
        );
    }

    @Test
    void shouldRejectStatusAbove599() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ApiErrorResponse(
                        600,
                        ApiErrorCode.INTERNAL_ERROR,
                        "Blad"
                )
        );
    }

    @Test
    void shouldRejectNullErrorCode() {

        assertThrows(
                NullPointerException.class,
                () -> new ApiErrorResponse(
                        400,
                        null,
                        "Blad"
                )
        );
    }

    @Test
    void shouldRejectNullMessage() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ApiErrorResponse(
                        400,
                        ApiErrorCode.INVALID_REQUEST,
                        null
                )
        );
    }

    @Test
    void shouldRejectEmptyMessage() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ApiErrorResponse(
                        400,
                        ApiErrorCode.INVALID_REQUEST,
                        ""
                )
        );
    }

    @Test
    void shouldRejectBlankMessage() {

        assertThrows(
                IllegalArgumentException.class,
                () -> new ApiErrorResponse(
                        400,
                        ApiErrorCode.INVALID_REQUEST,
                        "    "
                )
        );
    }

    @Test
    void shouldCreateSpamErrorResponse() {

        ApiErrorResponse response =
                new ApiErrorResponse(
                        429,
                        ApiErrorCode.SPAM_DETECTED,
                        "Przekroczono limit wiadomosci"
                );

        assertEquals(429, response.status());

        assertEquals(
                ApiErrorCode.SPAM_DETECTED,
                response.code()
        );
    }
}