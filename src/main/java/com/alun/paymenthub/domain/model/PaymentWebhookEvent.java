package com.alun.paymenthub.domain.model;

/**
 * Sealed hierarchy representing inbound payment webhook events for exhaustive pattern matching.
 */
public sealed interface PaymentWebhookEvent
        permits PaymentWebhookEvent.Approved, PaymentWebhookEvent.Failed, PaymentWebhookEvent.Refunded {

    GatewayType gateway();

    String externalEventId();

    String externalTransactionId();

    String eventType();

    record Approved(
            GatewayType gateway,
            String externalEventId,
            String externalTransactionId
    ) implements PaymentWebhookEvent {
        @Override
        public String eventType() {
            return "PAYMENT_APPROVED";
        }
    }

    record Failed(
            GatewayType gateway,
            String externalEventId,
            String externalTransactionId,
            String reason
    ) implements PaymentWebhookEvent {
        @Override
        public String eventType() {
            return "PAYMENT_FAILED";
        }
    }

    record Refunded(
            GatewayType gateway,
            String externalEventId,
            String externalTransactionId,
            String reason
    ) implements PaymentWebhookEvent {
        @Override
        public String eventType() {
            return "PAYMENT_REFUNDED";
        }
    }
}
