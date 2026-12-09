package com.alun.paymenthub.domain.model;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

/**
 * Generates a canonical SHA-256 hash of a payment request to detect Idempotency-Key payload mismatches.
 */
public final class RequestHasher {

    private RequestHasher() {
    }

    public static String sha256(
            Tenant tenant,
            PaymentMethod method,
            BigDecimal basePrice,
            BigDecimal couponDiscount,
            int installments
    ) {
        BigDecimal normalizedBase = basePrice.setScale(2, RoundingMode.HALF_UP);
        BigDecimal normalizedCoupon = (couponDiscount != null ? couponDiscount : BigDecimal.ZERO)
                .setScale(2, RoundingMode.HALF_UP);

        String canonical = "%s|%s|%s|%s|%d".formatted(
                tenant.name(),
                method.name(),
                normalizedBase.toPlainString(),
                normalizedCoupon.toPlainString(),
                installments
        );

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hashBytes = digest.digest(canonical.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hashBytes);
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 algorithm unavailable", ex);
        }
    }
}
