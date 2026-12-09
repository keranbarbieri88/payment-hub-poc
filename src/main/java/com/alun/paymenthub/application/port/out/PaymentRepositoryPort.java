package com.alun.paymenthub.application.port.out;

import com.alun.paymenthub.domain.model.GatewayType;
import com.alun.paymenthub.domain.model.OutboxEvent;
import com.alun.paymenthub.domain.model.Payment;
import com.alun.paymenthub.domain.model.PaymentWebhookEvent;
import com.alun.paymenthub.domain.model.Tenant;

import java.util.List;
import java.util.Optional;

/**
 * Essential output port #2: abstracts transactional persistence for payments, webhook dedup, and outbox.
 */
public interface PaymentRepositoryPort {

    Optional<Payment> findByTenantAndIdempotencyKey(Tenant tenant, String idempotencyKey);

    Optional<Payment> findByGatewayAndExternalTransactionId(GatewayType gateway, String externalTransactionId);

    Payment save(Payment payment);

    Payment saveWithOutbox(Payment payment, OutboxEvent outboxEvent);

    boolean isWebhookProcessed(GatewayType gateway, String externalEventId);

    Payment saveWebhookTransition(Payment payment, PaymentWebhookEvent webhookEvent, OutboxEvent outboxEvent);

    List<OutboxEvent> claimPendingOutboxEvents(int batchSize);

    void saveOutboxEvent(OutboxEvent event);
}
