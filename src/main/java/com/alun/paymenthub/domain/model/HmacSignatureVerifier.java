package com.alun.paymenthub.domain.model;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.InvalidKeyException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Constant-time HMAC-SHA256 verifier for inbound gateway webhooks.
 */
public final class HmacSignatureVerifier {

    private static final String ALGORITHM = "HmacSHA256";

    private HmacSignatureVerifier() {
    }

    public static String sign(String secret, String rawPayload) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), ALGORITHM));
            byte[] digest = mac.doFinal(rawPayload.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (NoSuchAlgorithmException | InvalidKeyException ex) {
            throw new IllegalStateException("Failed to compute HMAC-SHA256 signature", ex);
        }
    }

    public static boolean isValid(String secret, String rawPayload, String providedSignature) {
        if (secret == null || secret.isBlank() || rawPayload == null || providedSignature == null || providedSignature.isBlank()) {
            return false;
        }
        String expected = sign(secret, rawPayload);
        return MessageDigest.isEqual(
                expected.getBytes(StandardCharsets.UTF_8),
                providedSignature.trim().toLowerCase().getBytes(StandardCharsets.UTF_8)
        );
    }
}
