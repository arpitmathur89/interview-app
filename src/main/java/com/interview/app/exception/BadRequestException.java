package com.interview.app.exception;

/**
 * Thrown by the service when a well-formed request has a value that is invalid for the current data, e.g. a
 * playlist position past the end. {@link ApiExceptionHandler#badRequestRule} turns it into <b>400 Bad Request</b>.
 * Unchecked, so it rolls back the current transaction.
 */
public class BadRequestException extends RuntimeException {

    /** @param message shown to the client, so it should say what was wrong */
    public BadRequestException(String message) { super(message); }
}
