package com.alun.paymenthub.infrastructure.adapter.out.persistence;

import com.alun.paymenthub.domain.model.OutboxStatus;
import com.alun.paymenthub.domain.model.Tenant;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "outbox_events")
class OutboxEventJpaEntity {

    @Id
    private UUID id;

    @Column(name = "aggregate_id", nullable = false)
    private UUID aggregateId;

    @Enumerated(EnumType.STRING)
    @Column(name = "tenant_id", nullable = false, length = 32)
    private Tenant tenant;

    @Column(name = "event_type", nullable = false, length = 64)
    private String eventType;

    @Column(name = "payload", nullable = false)
    private String payload;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private OutboxStatus status;

    @Column(name = "attempts", nullable = false)
    private int attempts;

    @Column(name = "last_error")
    private String lastError;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    protected OutboxEventJpaEntity() {
    }

    OutboxEventJpaEntity(
            UUID id,
            UUID aggregateId,
            Tenant tenant,
            String eventType,
            String payload,
            OutboxStatus status,
            int attempts,
            String lastError,
            Instant createdAt,
            Instant sentAt
    ) {
        this.id = id;
        this.aggregateId = aggregateId;
        this.tenant = tenant;
        this.eventType = eventType;
        this.payload = payload;
        this.status = status;
        this.attempts = attempts;
        this.lastError = lastError;
        this.createdAt = createdAt;
        this.sentAt = sentAt;
    }

    UUID getId() { return id; }
    UUID getAggregateId() { return aggregateId; }
    Tenant getTenant() { return tenant; }
    String getEventType() { return eventType; }
    String getPayload() { return payload; }
    OutboxStatus getStatus() { return status; }
    int getAttempts() { return attempts; }
    String getLastError() { return lastError; }
    Instant getCreatedAt() { return createdAt; }
    Instant getSentAt() { return sentAt; }
}
