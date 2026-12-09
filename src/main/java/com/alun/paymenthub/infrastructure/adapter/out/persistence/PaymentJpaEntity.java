package com.alun.paymenthub.infrastructure.adapter.out.persistence;

import com.alun.paymenthub.domain.model.GatewayType;
import com.alun.paymenthub.domain.model.PaymentMethod;
import com.alun.paymenthub.domain.model.PaymentStatus;
import com.alun.paymenthub.domain.model.Tenant;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "payments")
class PaymentJpaEntity {

    @Id
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "tenant_id", nullable = false, length = 32)
    private Tenant tenant;

    @Column(name = "idempotency_key", nullable = false, length = 128)
    private String idempotencyKey;

    @Column(name = "request_hash", nullable = false, length = 64)
    private String requestHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "payment_method", nullable = false, length = 32)
    private PaymentMethod paymentMethod;

    @Enumerated(EnumType.STRING)
    @Column(name = "routed_gateway", nullable = false, length = 32)
    private GatewayType routedGateway;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private PaymentStatus status;

    @Column(name = "subtotal", nullable = false, precision = 19, scale = 2)
    private BigDecimal subtotal;

    @Column(name = "coupon_discount", nullable = false, precision = 19, scale = 2)
    private BigDecimal couponDiscount;

    @Column(name = "pix_discount", nullable = false, precision = 19, scale = 2)
    private BigDecimal pixDiscount;

    @Column(name = "total_amount", nullable = false, precision = 19, scale = 2)
    private BigDecimal totalAmount;

    @Column(name = "installments", nullable = false)
    private int installments;

    @Column(name = "external_transaction_id", length = 128)
    private String externalTransactionId;

    @Column(name = "action_payload")
    private String actionPayload;

    @Column(name = "failure_reason")
    private String failureReason;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private Long version;

    protected PaymentJpaEntity() {
    }

    PaymentJpaEntity(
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

    UUID getId() { return id; }
    Tenant getTenant() { return tenant; }
    String getIdempotencyKey() { return idempotencyKey; }
    String getRequestHash() { return requestHash; }
    PaymentMethod getPaymentMethod() { return paymentMethod; }
    GatewayType getRoutedGateway() { return routedGateway; }
    PaymentStatus getStatus() { return status; }
    BigDecimal getSubtotal() { return subtotal; }
    BigDecimal getCouponDiscount() { return couponDiscount; }
    BigDecimal getPixDiscount() { return pixDiscount; }
    BigDecimal getTotalAmount() { return totalAmount; }
    int getInstallments() { return installments; }
    String getExternalTransactionId() { return externalTransactionId; }
    String getActionPayload() { return actionPayload; }
    String getFailureReason() { return failureReason; }
    Instant getCreatedAt() { return createdAt; }
    Instant getUpdatedAt() { return updatedAt; }
    Long getVersion() { return version; }
}
