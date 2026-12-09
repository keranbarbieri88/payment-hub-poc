package com.alun.paymenthub.domain.exception;

/**
 * Thrown when a concurrent request arrives with the same Idempotency-Key while the first is still PROCESSING.
 */
public class IdempotencyConflictException extends DomainException {

    public IdempotencyConflictException(String message) {
        super(message);
    }
}
