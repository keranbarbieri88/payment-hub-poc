package com.alun.paymenthub.domain.exception;

/**
 * Base exception for pure domain rule violations (no framework dependencies).
 */
public class DomainException extends RuntimeException {

    public DomainException(String message) {
        super(message);
    }
}
