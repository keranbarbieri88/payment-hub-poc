package com.alun.paymenthub.infrastructure.adapter.out.persistence;

import com.alun.paymenthub.domain.model.GatewayType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "processed_webhook_events")
class ProcessedWebhookEventJpaEntity {

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "gateway", nullable = false, length = 32)
    private GatewayType gateway;

    @Column(name = "external_event_id", nullable = false, length = 128)
    private String externalEventId;

    @Column(name = "payment_id", nullable = false)
    private UUID paymentId;

    @Column(name = "event_type", nullable = false, length = 32)
    private String eventType;

    @Column(name = "processed_at", nullable = false)
    private Instant processedAt;

    protected ProcessedWebhookEventJpaEntity() {
    }

    ProcessedWebhookEventJpaEntity(
            UUID id,
            GatewayType gateway,
            String externalEventId,
            UUID paymentId,
            String eventType,
            Instant processedAt
    ) {
        this.id = id;
        this.gateway = gateway;
        this.externalEventId = externalEventId;
        this.paymentId = paymentId;
        this.eventType = eventType;
        this.processedAt = processedAt;
    }
}
