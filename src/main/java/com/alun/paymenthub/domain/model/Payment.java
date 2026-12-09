package com.alun.paymenthub.domain.model;

import com.alun.paymenthub.domain.exception.DomainException;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

/**
 * Pure domain aggregate representing a payment transaction and its idempotency metadata.
 */
public class Payment {

    private final UUID id;
    private final Tenant tenant;
    private final String idempotencyKey;
    private final String requestHash;
    private final PaymentMethod paymentMethod;
    private final GatewayType routedGateway;
    private PaymentStatus status;
    private final BigDecimal subtotal;
    private final BigDecimal couponDiscount;
    private final BigDecimal pixDiscount;
    private final BigDecimal totalAmount;
    private final int installments;
    private String externalTransactionId;
    private String actionPayload;
    private String failureReason;
    private final Instant createdAt;
    private Instant updatedAt;
    private final Long version;

    public Payment(
            UUID id,
            Tenant tenant,
            String idempotencyKey,
            String requestHash,
            PaymentMethod paymentMethod,
            GatewayType routedGateway,
            PaymentStatus status,
            BigDecimal subtotal,
            BigDecimal couponDiscount,
            BigDecimal pixDiscount,
            BigDecimal totalAmount,
            int installments,
            String externalTransactionId,
            String actionPayload,
            String failureReason,
            Instant createdAt,
            Instant updatedAt,
            Long version
    ) {
        this.id = id;
        this.tenant = tenant;
        this.idempotencyKey = idempotencyKey;
        this.requestHash = requestHash;
        this.paymentMethod = paymentMethod;
        this.routedGateway = routedGateway;
        this.status = status;
        this.subtotal = subtotal;
        this.couponDiscount = couponDiscount;
        this.pixDiscount = pixDiscount;
        this.totalAmount = totalAmount;
        this.installments = installments;
        this.externalTransactionId = externalTransactionId;
        this.actionPayload = actionPayload;
        this.failureReason = failureReason;
        this.createdAt = createdAt;
        this.updatedAt = updatedAt;
        this.version = version;
    }

    public static Payment startProcessing(
            PriceQuote quote,
            String idempotencyKey,
            String requestHash,
            int installments
    ) {
        if (idempotencyKey == null || idempotencyKey.isBlank()) {
            throw new DomainException("Idempotency-Key is required");
        }
        Instant now = Instant.now();
        return new Payment(
                UUID.randomUUID(),
                quote.tenant(),
                idempotencyKey.trim(),
                requestHash,
                quote.paymentMethod(),
                quote.routedGateway(),
                PaymentStatus.PROCESSING,
                quote.subtotal(),
                quote.couponDiscount(),
                quote.pixDiscount(),
                quote.total(),
                installments,
                null,
                null,
                null,
                now,
                now,
                null
        );
    }

    public void markApproved(String externalTransactionId) {
        switch (this.status) {
            case PROCESSING, PENDING_ACTION -> {
                this.status = PaymentStatus.APPROVED;
                this.externalTransactionId = externalTransactionId;
                this.updatedAt = Instant.now();
            }
            case APPROVED, FAILED, REFUNDED -> throw new DomainException(
                    "Invalid state transition: %s -> APPROVED".formatted(this.status));
        }
    }

    public void markPendingAction(String externalTransactionId, String actionPayload) {
        if (this.status != PaymentStatus.PROCESSING) {
            throw new DomainException("Invalid state transition: %s -> PENDING_ACTION".formatted(this.status));
        }
        this.status = PaymentStatus.PENDING_ACTION;
        this.externalTransactionId = externalTransactionId;
        this.actionPayload = actionPayload;
        this.updatedAt = Instant.now();
    }

    public void markFailed(String reason) {
        switch (this.status) {
            case PROCESSING, PENDING_ACTION -> {
                this.status = PaymentStatus.FAILED;
                this.failureReason = reason;
                this.updatedAt = Instant.now();
            }
            case APPROVED, FAILED, REFUNDED -> throw new DomainException(
                    "Invalid state transition: %s -> FAILED".formatted(this.status));
        }
    }

    public void markRefunded(String reason) {
        switch (this.status) {
            case APPROVED -> {
                this.status = PaymentStatus.REFUNDED;
                this.failureReason = reason;
                this.updatedAt = Instant.now();
            }
            case PROCESSING, PENDING_ACTION, FAILED, REFUNDED -> throw new DomainException(
                    "Invalid state transition: %s -> REFUNDED".formatted(this.status));
        }
    }

    public void applyWebhook(PaymentWebhookEvent event) {
        switch (event) {
            case PaymentWebhookEvent.Approved approved -> markApproved(approved.externalTransactionId());
            case PaymentWebhookEvent.Failed failed -> markFailed(failed.reason());
            case PaymentWebhookEvent.Refunded refunded -> markRefunded(refunded.reason());
        }
    }

    public UUID id() { return id; }
    public Tenant tenant() { return tenant; }
    public String idempotencyKey() { return idempotencyKey; }
    public String requestHash() { return requestHash; }
    public PaymentMethod paymentMethod() { return paymentMethod; }
    public GatewayType routedGateway() { return routedGateway; }
    public PaymentStatus status() { return status; }
    public BigDecimal subtotal() { return subtotal; }
    public BigDecimal couponDiscount() { return couponDiscount; }
    public BigDecimal pixDiscount() { return pixDiscount; }
    public BigDecimal totalAmount() { return totalAmount; }
    public int installments() { return installments; }
    public String externalTransactionId() { return externalTransactionId; }
    public String actionPayload() { return actionPayload; }
    public String failureReason() { return failureReason; }
    public Instant createdAt() { return createdAt; }
    public Instant updatedAt() { return updatedAt; }
    public Long version() { return version; }
}
