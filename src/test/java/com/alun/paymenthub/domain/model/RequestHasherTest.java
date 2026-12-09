package com.alun.paymenthub.domain.model;

import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

class RequestHasherTest {

    @Test
    void shouldGenerateIdenticalHashRegardlessOfBigDecimalTrailingZeros() {
        String hashA = RequestHasher.sha256(
                Tenant.ALURA,
                PaymentMethod.CREDIT_CARD,
                new BigDecimal("1464.0"),
                null,
                12
        );
        String hashB = RequestHasher.sha256(
                Tenant.ALURA,
                PaymentMethod.CREDIT_CARD,
                new BigDecimal("1464.00"),
                new BigDecimal("0.00"),
                12
        );

        assertEquals(64, hashA.length());
        assertEquals(hashA, hashB);
    }

    @Test
    void shouldGenerateDifferentHashWhenPayloadDiffers() {
        String baseHash = RequestHasher.sha256(
                Tenant.ALURA,
                PaymentMethod.CREDIT_CARD,
                new BigDecimal("1464.00"),
                BigDecimal.ZERO,
                12
        );
        String differentAmountHash = RequestHasher.sha256(
                Tenant.ALURA,
                PaymentMethod.CREDIT_CARD,
                new BigDecimal("1465.00"),
                BigDecimal.ZERO,
                12
        );
        String differentTenantHash = RequestHasher.sha256(
                Tenant.PM3,
                PaymentMethod.CREDIT_CARD,
                new BigDecimal("1464.00"),
                BigDecimal.ZERO,
                12
        );

        assertNotEquals(baseHash, differentAmountHash);
        assertNotEquals(baseHash, differentTenantHash);
    }
}
