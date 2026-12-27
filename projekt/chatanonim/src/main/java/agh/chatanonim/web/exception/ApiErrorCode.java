package agh.chatanonim.web.exception;

// Kody bledow zwracanych przez API
public enum ApiErrorCode {

    INVALID_REQUEST,
    VALIDATION_ERROR,
    UNAUTHORIZED,
    ACCESS_DENIED,
    RESOURCE_NOT_FOUND,
    INVALID_STATE,
    REGISTRATION_CONFLICT,
    SPAM_DETECTED,
    TOKEN_DELIVERY_FAILED,
    INTERNAL_ERROR
}