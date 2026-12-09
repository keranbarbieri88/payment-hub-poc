package com.alun.paymenthub.infrastructure.adapter.out.persistence;

import com.alun.paymenthub.application.port.out.PaymentRepositoryPort;
import com.alun.paymenthub.domain.model.GatewayType;
import com.alun.paymenthub.domain.model.OutboxEvent;
import com.alun.paymenthub.domain.model.Payment;
import com.alun.paymenthub.domain.model.PaymentWebhookEvent;
import com.alun.paymenthub.domain.model.Tenant;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Component
public class PaymentPersistenceAdapter implements PaymentRepositoryPort {

    private final SpringDataPaymentRepository paymentRepository;
    private final SpringDataWebhookEventRepository webhookEventRepository;
    private final SpringDataOutboxRepository outboxRepository;

    public PaymentPersistenceAdapter(
            SpringDataPaymentRepository paymentRepository,
            SpringDataWebhookEventRepository webhookEventRepository,
            SpringDataOutboxRepository outboxRepository
    ) {
        this.paymentRepository = paymentRepository;
        this.webhookEventRepository = webhookEventRepository;
        this.outboxRepository = outboxRepository;
    }

    @Override
    public Optional<Payment> findByTenantAndIdempotencyKey(Tenant tenant, String idempotencyKey) {
        return paymentRepository.findByTenantAndIdempotencyKey(tenant, idempotencyKey).map(this::toDomain);
    }

    @Override
    public Optional<Payment> findByGatewayAndExternalTransactionId(GatewayType gateway, String externalTransactionId) {
        return paymentRepository.findByRoutedGatewayAndExternalTransactionId(gateway, externalTransactionId)
                .map(this::toDomain);
    }

    @Override
    public Payment save(Payment payment) {
        PaymentJpaEntity saved = paymentRepository.saveAndFlush(toEntity(payment));
        return toDomain(saved);
    }

    @Override
    @Transactional
    public Payment saveWithOutbox(Payment payment, OutboxEvent outboxEvent) {
        PaymentJpaEntity saved = paymentRepository.saveAndFlush(toEntity(payment));
        if (outboxEvent != null) {
            outboxRepository.save(toOutboxEntity(outboxEvent));
        }
        return toDomain(saved);
    }

    @Override
    public boolean isWebhookProcessed(GatewayType gateway, String externalEventId) {
        return webhookEventRepository.existsByGatewayAndExternalEventId(gateway, externalEventId);
    }

    @Override
    @Transactional
    public Payment saveWebhookTransition(Payment payment, PaymentWebhookEvent webhookEvent, OutboxEvent outboxEvent) {
        webhookEventRepository.saveAndFlush(new ProcessedWebhookEventJpaEntity(
                UUID.randomUUID(),
                webhookEvent.gateway(),
                webhookEvent.externalEventId(),
                payment.id(),
                webhookEvent.eventType(),
                Instant.now()
        ));
        PaymentJpaEntity saved = paymentRepository.saveAndFlush(toEntity(payment));
        if (outboxEvent != null) {
            outboxRepository.save(toOutboxEntity(outboxEvent));
        }
        return toDomain(saved);
    }

    @Override
    public List<OutboxEvent> claimPendingOutboxEvents(int batchSize) {
        return outboxRepository.claimPendingBatch(batchSize).stream()
                .map(this::toOutboxDomain)
                .toList();
    }

    @Override
    public void saveOutboxEvent(OutboxEvent event) {
        outboxRepository.save(toOutboxEntity(event));
    }

    private PaymentJpaEntity toEntity(Payment payment) {
        return new PaymentJpaEntity(
                payment.id(),
                payment.tenant(),
                payment.idempotencyKey(),
                payment.requestHash(),
                payment.paymentMethod(),
                payment.routedGateway(),
                payment.status(),
                payment.subtotal(),
                payment.couponDiscount(),
                payment.pixDiscount(),
                payment.totalAmount(),
                payment.installments(),
                payment.externalTransactionId(),
                payment.actionPayload(),
                payment.failureReason(),
                payment.createdAt(),
                payment.updatedAt(),
                payment.version()
        );
    }

    private Payment toDomain(PaymentJpaEntity entity) {
        return new Payment(
                entity.getId(),
                entity.getTenant(),
                entity.getIdempotencyKey(),
                entity.getRequestHash(),
                entity.getPaymentMethod(),
                entity.getRoutedGateway(),
                entity.getStatus(),
                entity.getSubtotal(),
                entity.getCouponDiscount(),
                entity.getPixDiscount(),
                entity.getTotalAmount(),
                entity.getInstallments(),
                entity.getExternalTransactionId(),
                entity.getActionPayload(),
                entity.getFailureReason(),
                entity.getCreatedAt(),
                entity.getUpdatedAt(),
                entity.getVersion()
        );
    }

    private OutboxEventJpaEntity toOutboxEntity(OutboxEvent event) {
        return new OutboxEventJpaEntity(
                event.id(),
                event.aggregateId(),
                event.tenant(),
                event.eventType(),
                event.payload(),
                event.status(),
                event.attempts(),
                event.lastError(),
                event.createdAt(),
                event.sentAt()
        );
    }

    private OutboxEvent toOutboxDomain(OutboxEventJpaEntity entity) {
        return new OutboxEvent(
                entity.getId(),
                entity.getAggregateId(),
                entity.getTenant(),
                entity.getEventType(),
                entity.getPayload(),
                entity.getStatus(),
                entity.getAttempts(),
                entity.getLastError(),
                entity.getCreatedAt(),
                entity.getSentAt()
        );
    }
}
