package agh.chatanonim.web.exception;

import agh.chatanonim.web.dto.response.ApiErrorResponse;

import org.junit.jupiter.api.Test;
import org.springframework.http.ResponseEntity;

import static org.junit.jupiter.api.Assertions.*;

class GlobalExceptionHandlerTest {

    private final GlobalExceptionHandler handler =
            new GlobalExceptionHandler();

    @Test
    void shouldHandleInvalidRequest() {

        checkError(
                handler.handleInvalidRequest(),
                400,
                ApiErrorCode.INVALID_REQUEST
        );
    }

    @Test
    void shouldHandleValidationError() {

        checkError(
                handler.handleValidation(),
                400,
                ApiErrorCode.VALIDATION_ERROR
        );
    }

    @Test
    void shouldHandleInvalidJson() {

        checkError(
                handler.handleInvalidJson(),
                400,
                ApiErrorCode.INVALID_REQUEST
        );
    }

    @Test
    void shouldHandleInvalidParameter() {

        checkError(
                handler.handleInvalidParameter(),
                400,
                ApiErrorCode.INVALID_REQUEST
        );
    }

    @Test
    void shouldHandleAccessDenied() {

        checkError(
                handler.handleAccessDenied(),
                403,
                ApiErrorCode.ACCESS_DENIED
        );
    }

    @Test
    void shouldHandleInvalidState() {

        checkError(
                handler.handleInvalidState(),
                409,
                ApiErrorCode.INVALID_STATE
        );
    }

    @Test
    void shouldHandleSpam() {

        checkError(
                handler.handleSpam(),
                429,
                ApiErrorCode.SPAM_DETECTED
        );
    }

    @Test
    void shouldHandleTokenDeliveryError() {

        checkError(
                handler.handleTokenDelivery(),
                503,
                ApiErrorCode.TOKEN_DELIVERY_FAILED
        );
    }

    @Test
    void shouldHandleDatabaseError() {

        checkError(
                handler.handleDatabaseError(),
                500,
                ApiErrorCode.INTERNAL_ERROR
        );
    }

    @Test
    void shouldReturnSafeDatabaseErrorMessage() {

        ApiErrorResponse body =
                handler.handleDatabaseError().getBody();

        assertNotNull(body);

        assertEquals(
                "Wewnetrzny blad serwera",
                body.message()
        );
    }

    // Wspolne sprawdzanie odpowiedzi API
    private void checkError(
            ResponseEntity<ApiErrorResponse> response,
            int expectedStatus,
            ApiErrorCode expectedCode) {

        assertEquals(
                expectedStatus,
                response.getStatusCode().value()
        );

        ApiErrorResponse body = response.getBody();

        assertNotNull(body);

        assertEquals(expectedStatus, body.status());
        assertEquals(expectedCode, body.code());

        assertNotNull(body.message());
        assertFalse(body.message().isBlank());
    }
}