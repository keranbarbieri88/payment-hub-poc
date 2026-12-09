package com.alun.paymenthub.domain.model;

import java.time.Instant;
import java.util.UUID;

/**
 * Pure domain representation of a Transactional Outbox event.
 */
public class OutboxEvent {

    private final UUID id;
    private final UUID aggregateId;
    private final Tenant tenant;
    private final String eventType;
    private final String payload;
    private OutboxStatus status;
    private int attempts;
    private String lastError;
    private final Instant createdAt;
    private Instant sentAt;

    public OutboxEvent(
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

    public static OutboxEvent pending(UUID aggregateId, Tenant tenant, String eventType, String payload) {
        return new OutboxEvent(
                UUID.randomUUID(),
                aggregateId,
                tenant,
                eventType,
                payload,
                OutboxStatus.PENDING,
                0,
                null,
                Instant.now(),
                null
        );
    }

    public void markSent() {
        this.status = OutboxStatus.SENT;
        this.sentAt = Instant.now();
        this.lastError = null;
    }

    public void recordFailure(String errorMessage, int maxAttempts) {
        this.attempts++;
        this.lastError = errorMessage;
        if (this.attempts >= maxAttempts) {
            this.status = OutboxStatus.FAILED;
        }
    }

    public UUID id() { return id; }
    public UUID aggregateId() { return aggregateId; }
    public Tenant tenant() { return tenant; }
    public String eventType() { return eventType; }
    public String payload() { return payload; }
    public OutboxStatus status() { return status; }
    public int attempts() { return attempts; }
    public String lastError() { return lastError; }
    public Instant createdAt() { return createdAt; }
    public Instant sentAt() { return sentAt; }
}
