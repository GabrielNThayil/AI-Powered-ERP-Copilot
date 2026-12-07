package com.example.erp.exception;

/**
 * Business-rule violation (not found, duplicate, invalid state, permission).
 * Turned into a 400 response with the message by {@link GlobalExceptionHandler}.
 */
public class AppException extends RuntimeException {

    public AppException(String message) {
        super(message);
    }

    public AppException(String message, Throwable cause) {
        super(message, cause);
    }
}
