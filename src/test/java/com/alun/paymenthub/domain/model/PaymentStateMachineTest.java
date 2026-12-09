package com.alun.paymenthub.domain.model;

import com.alun.paymenthub.domain.exception.DomainException;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class PaymentStateMachineTest {

    private Payment newProcessingPayment() {
        PriceQuote quote = PricingCalculator.calculate(
                Tenant.ALURA,
                PaymentMethod.PIX,
                new BigDecimal("1464.00"),
                BigDecimal.ZERO,
                1
        );
        return Payment.startProcessing(quote, "key-1", "hash-1", 1);
    }

    @Test
    void shouldAllowPendingActionToApprovedAndThenRefunded() {
        Payment payment = newProcessingPayment();
        payment.markPendingAction("malga_pix_123", "qr_code");
        assertEquals(PaymentStatus.PENDING_ACTION, payment.status());

        payment.applyWebhook(new PaymentWebhookEvent.Approved(GatewayType.MALGA, "evt-1", "malga_pix_123"));
        assertEquals(PaymentStatus.APPROVED, payment.status());

        payment.applyWebhook(new PaymentWebhookEvent.Refunded(GatewayType.MALGA, "evt-2", "malga_pix_123", "7-day guarantee"));
        assertEquals(PaymentStatus.REFUNDED, payment.status());
    }

    @Test
    void shouldBlockInvalidTransitionFromRefundedToApproved() {
        Payment payment = newProcessingPayment();
        payment.markApproved("malga_cc_123");
        payment.markRefunded("customer request");

        assertThrows(DomainException.class, () ->
                payment.applyWebhook(new PaymentWebhookEvent.Approved(GatewayType.MALGA, "evt-late", "malga_cc_123"))
        );
    }

    @Test
    void shouldBlockInvalidTransitionFromApprovedToFailed() {
        Payment payment = newProcessingPayment();
        payment.markApproved("malga_cc_123");

        assertThrows(DomainException.class, () ->
                payment.applyWebhook(new PaymentWebhookEvent.Failed(GatewayType.MALGA, "evt-stale", "malga_cc_123", "timeout"))
        );
    }

    @Test
    void shouldBlockRefundWhenPaymentIsNotApproved() {
        Payment payment = newProcessingPayment();
        payment.markPendingAction("malga_pix_123", "qr_code");

        assertThrows(DomainException.class, () -> payment.markRefunded("cannot refund pending pix"));
    }
}
