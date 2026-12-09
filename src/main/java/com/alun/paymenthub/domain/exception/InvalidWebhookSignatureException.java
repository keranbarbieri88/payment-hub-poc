package com.alun.paymenthub.domain.exception;

/**
 * Thrown when a webhook request fails HMAC-SHA256 signature verification.
 */
public class InvalidWebhookSignatureException extends RuntimeException {

    public InvalidWebhookSignatureException(String message) {
        super(message);
    }
}
