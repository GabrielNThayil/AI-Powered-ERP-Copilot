package com.example.erp.exception;

/**
 * A requested record (employee, department, expense, leave request, user) does not exist.
 * Returned to the client as HTTP 404 by {@link GlobalExceptionHandler}.
 */
public class ResourceNotFoundException extends AppException {

    public ResourceNotFoundException(String message) {
        super(message);
    }
}
