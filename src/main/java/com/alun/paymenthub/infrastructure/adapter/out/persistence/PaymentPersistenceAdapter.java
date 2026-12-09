package com.alun.paymenthub.infrastructure.adapter.out.persistence;

import com.alun.paymenthub.application.port.out.PaymentRepositoryPort;
import com.alun.paymenthub.domain.model.Payment;
import com.alun.paymenthub.domain.model.Tenant;
import org.springframework.stereotype.Component;

import java.util.Optional;

@Component
public class PaymentPersistenceAdapter implements PaymentRepositoryPort {

    private final SpringDataPaymentRepository repository;

    public PaymentPersistenceAdapter(SpringDataPaymentRepository repository) {
        this.repository = repository;
    }

    @Override
    public Optional<Payment> findByTenantAndIdempotencyKey(Tenant tenant, String idempotencyKey) {
        return repository.findByTenantAndIdempotencyKey(tenant, idempotencyKey).map(this::toDomain);
    }

    @Override
    public Payment save(Payment payment) {
        PaymentJpaEntity saved = repository.saveAndFlush(toEntity(payment));
        return toDomain(saved);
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
}
