package com.alun.paymenthub.domain.model;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HmacSignatureVerifierTest {

    private static final String SECRET = "alun-test-secret";

    @Test
    void shouldAcceptValidSignatureRegardlessOfHexCase() {
        String payload = "{\"gateway\":\"MALGA\",\"externalEventId\":\"evt_1\"}";
        String signature = HmacSignatureVerifier.sign(SECRET, payload);

        assertTrue(HmacSignatureVerifier.isValid(SECRET, payload, signature));
        assertTrue(HmacSignatureVerifier.isValid(SECRET, payload, signature.toUpperCase()));
    }

    @Test
    void shouldRejectTamperedPayloadOrInvalidSignature() {
        String payload = "{\"gateway\":\"MALGA\",\"externalEventId\":\"evt_1\"}";
        String signature = HmacSignatureVerifier.sign(SECRET, payload);

        assertFalse(HmacSignatureVerifier.isValid(SECRET, payload + " ", signature));
        assertFalse(HmacSignatureVerifier.isValid(SECRET, payload, "deadbeef"));
        assertFalse(HmacSignatureVerifier.isValid(SECRET, payload, null));
    }
}
