package com.gestattente.waitingroom.common.response;

import java.time.Instant;

/** Utilisé par le @RestControllerAdvice global (étape 23). */
public record ErrorResponse(boolean success, String message, String errorCode, Instant timestamp) {

    public static ErrorResponse of(String errorCode, String message) {
        return new ErrorResponse(false, message, errorCode, Instant.now());
    }
}
