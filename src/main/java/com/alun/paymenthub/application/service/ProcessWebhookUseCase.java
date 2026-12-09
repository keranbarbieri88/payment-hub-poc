package com.alun.paymenthub.application.service;

import com.alun.paymenthub.application.port.out.PaymentRepositoryPort;
import com.alun.paymenthub.domain.exception.DomainException;
import com.alun.paymenthub.domain.exception.InvalidWebhookSignatureException;
import com.alun.paymenthub.domain.model.GatewayType;
import com.alun.paymenthub.domain.model.HmacSignatureVerifier;
import com.alun.paymenthub.domain.model.OutboxEvent;
import com.alun.paymenthub.domain.model.Payment;
import com.alun.paymenthub.domain.model.PaymentStatus;
import com.alun.paymenthub.domain.model.PaymentWebhookEvent;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Processes inbound gateway webhooks with HMAC-SHA256 verification, idempotency,
 * domain state-machine enforcement, and atomic Transactional Outbox recording.
 */
@Service
public class ProcessWebhookUseCase {

    private final PaymentRepositoryPort paymentRepository;
    private final ObjectMapper objectMapper;
    private final String hmacSecret;

    public ProcessWebhookUseCase(
            PaymentRepositoryPort paymentRepository,
            ObjectMapper objectMapper,
            @Value("${webhook.hmac-secret}") String hmacSecret
    ) {
        this.paymentRepository = paymentRepository;
        this.objectMapper = objectMapper;
        this.hmacSecret = hmacSecret;
    }

    @Transactional
    public WebhookResult process(String signature, String rawPayload) {
        if (!HmacSignatureVerifier.isValid(hmacSecret, rawPayload, signature)) {
            throw new InvalidWebhookSignatureException("Invalid or missing X-Webhook-Signature");
        }

        WebhookPayload payload = deserialize(rawPayload);
        PaymentWebhookEvent event = toDomainEvent(payload);

        if (paymentRepository.isWebhookProcessed(event.gateway(), event.externalEventId())) {
            return new WebhookResult(true, event.externalEventId(), null);
        }

        Payment payment = paymentRepository.findByGatewayAndExternalTransactionId(
                        event.gateway(),
                        event.externalTransactionId()
                )
                .orElseThrow(() -> new DomainException("Payment not found for gateway=%s and externalTransactionId=%s"
                        .formatted(event.gateway(), event.externalTransactionId())));

        payment.applyWebhook(event);

        OutboxEvent outboxEvent = buildOutboxIfApplicable(payment, event);
        try {
            Payment saved = paymentRepository.saveWebhookTransition(payment, event, outboxEvent);
            return new WebhookResult(false, event.externalEventId(), saved.status());
        } catch (DataIntegrityViolationException duplicateRace) {
            return new WebhookResult(true, event.externalEventId(), null);
        }
    }

    private WebhookPayload deserialize(String rawPayload) {
        try {
            return objectMapper.readValue(rawPayload, WebhookPayload.class);
        } catch (JsonProcessingException ex) {
            throw new DomainException("Malformed webhook JSON payload");
        }
    }

    private PaymentWebhookEvent toDomainEvent(WebhookPayload payload) {
        if (payload.gateway() == null || payload.externalEventId() == null || payload.externalEventId().isBlank()
                || payload.externalTransactionId() == null || payload.externalTransactionId().isBlank()
                || payload.status() == null) {
            throw new DomainException("Webhook payload missing required fields");
        }
        return switch (payload.status()) {
            case APPROVED -> new PaymentWebhookEvent.Approved(
                    payload.gateway(), payload.externalEventId(), payload.externalTransactionId());
            case FAILED -> new PaymentWebhookEvent.Failed(
                    payload.gateway(), payload.externalEventId(), payload.externalTransactionId(), payload.reason());
            case REFUNDED -> new PaymentWebhookEvent.Refunded(
                    payload.gateway(), payload.externalEventId(), payload.externalTransactionId(), payload.reason());
            case PROCESSING, PENDING_ACTION -> throw new DomainException(
                    "Webhook cannot transition payment to status %s".formatted(payload.status()));
        };
    }

    private OutboxEvent buildOutboxIfApplicable(Payment payment, PaymentWebhookEvent event) {
        return switch (event) {
            case PaymentWebhookEvent.Approved ignored -> {
                String json = "{\"paymentId\":\"%s\",\"tenant\":\"%s\",\"amount\":%s,\"gateway\":\"%s\"}"
                        .formatted(payment.id(), payment.tenant(), payment.totalAmount().toPlainString(), payment.routedGateway());
                yield OutboxEvent.pending(payment.id(), payment.tenant(), "PAYMENT_APPROVED", json);
            }
            case PaymentWebhookEvent.Refunded refunded -> {
                String json = "{\"paymentId\":\"%s\",\"tenant\":\"%s\",\"reason\":\"%s\"}"
                        .formatted(payment.id(), payment.tenant(), refunded.reason() != null ? refunded.reason() : "");
                yield OutboxEvent.pending(payment.id(), payment.tenant(), "PAYMENT_REFUNDED", json);
            }
            case PaymentWebhookEvent.Failed ignored -> null;
        };
    }

    public record WebhookPayload(
            GatewayType gateway,
            String externalEventId,
            String externalTransactionId,
            PaymentStatus status,
            String reason
    ) {
    }

    public record WebhookResult(
            boolean duplicate,
            String externalEventId,
            PaymentStatus currentStatus
    ) {
    }
}
